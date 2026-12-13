package software.coley.bentofx.persistence;

import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;
import software.coley.bentofx.Bento;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.persistence.gson.GsonLayoutCodec;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.FormatVersion;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.WindowData;
import software.coley.bentofx.persistence.util.TestLayoutUtil;

import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link LayoutPersistence} and {@link AtomicFiles}, with the real Gson codec.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class LayoutPersistenceTest {
	private static final String NOTE = "note";
	@TempDir
	Path dir;
	private final List<LayoutPersistence> managers = new ArrayList<>();
	private final List<Stage> stages = new ArrayList<>();

	@AfterEach
	void cleanUp(FxRobot robot) {
		robot.interact(() -> {
			managers.forEach(LayoutPersistence::close);
			stages.forEach(Stage::close);
		});
	}

	@Test
	void aSavedLayoutLoadsIntoAFreshInstanceWithTheSameCapture(FxRobot robot) {
		robot.interact(() -> {
			Path file = dir.resolve("layout.json");
			LayoutPersistence first = manager(live("root(a[a1,a2],b(c[c1],d[d1]))"));
			Dockable a1 = dockable(first, "a1");
			a1.getProperties().put(NOTE, "hello");
			first.setHooks(noteHooks(first));
			LayoutSnapshot saved = capture(first);

			save(first, file);

			Bento fresh = live("root(x[x1])");
			LayoutPersistence second = manager(fresh);
			second.setHooks(noteHooks(second));
			LoadResult result = load(second, file);

			assertThat(result.resolved()).as("by the hook, which was given the saved attributes").contains("a1");
			assertThat(dockable(second, "a1").getProperties().get(NOTE)).isEqualTo("hello");
			assertThat(capture(second)).isEqualTo(saved);
			assertThat(TestLayoutUtil.shape(fresh)).isEqualTo("root(a[a1,a2],b(c[c1],d[d1]))");
		});
	}

	@Test
	void captureAndRestoreWorkWithoutFiles(FxRobot robot) {
		robot.interact(() -> {
			LayoutPersistence persistence = manager(live("root(a[a1],b[b1])"));
			LayoutSnapshot before = capture(persistence);
			restore(persistence, TestLayoutUtil.snapshot("root(b[b1],a[a1,a2])"));

			assertThat(capture(persistence)).isNotEqualTo(before);
			restore(persistence, before);
			assertThat(capture(persistence)).isEqualTo(before);
			assertThat(persistence.lastPath()).isNull();
		});
	}

	@Test
	void aMissingDirectoryIsNotCreatedAndIsNamed(FxRobot robot) {
		robot.interact(() -> {
			LayoutPersistence persistence = manager(live("root(a[a1])"));
			Path missing = dir.resolve("missing");

			assertThatThrownBy(() -> persistence.save(missing.resolve("layout.json")))
					.isInstanceOf(LayoutPersistenceException.class)
					.hasMessageContaining("does not exist").hasMessageContaining(missing.toString());

			assertThat(missing).doesNotExist();
			assertThat(persistence.lastPath()).isNull();
		});
	}

	@Test
	void aFailedEncodeLeavesTheExistingFileAlone(FxRobot robot) throws IOException {
		Path file = dir.resolve("layout.json");
		Files.writeString(file, "old");
		robot.interact(() -> {
			LayoutCodec failing = new LayoutCodec() {
				@Override
				public void write(LayoutSnapshot snapshot, OutputStream out) throws LayoutPersistenceException {
					try {
						out.write("partial".getBytes(StandardCharsets.UTF_8)); // Never reaches the file.
					} catch (IOException e) {
						throw new AssertionError(e);
					}
					throw new LayoutPersistenceException("cannot encode");
				}

				@Override
				public LayoutSnapshot read(java.io.InputStream in) {
					throw new AssertionError();
				}
			};
			LayoutPersistence persistence = new LayoutPersistence(live("root(a[a1])"), failing, () -> null);
			managers.add(persistence);

			assertThatThrownBy(() -> persistence.save(file)).hasMessage("cannot encode");

			assertThat(persistence.lastPath()).isNull();
		});
		assertThat(file).hasContent("old");
		assertThat(files()).containsExactly("layout.json");
	}

	@Test
	void aTargetThatIsHeldOpenFailsWithoutLosingTheOldFileOrLeavingATempFile(FxRobot robot) throws IOException {
		Assumptions.assumeTrue(System.getProperty("os.name").toLowerCase().contains("win"),
				"Other systems replace a file that is open");
		Path file = dir.resolve("layout.json");
		Files.writeString(file, "old");
		try (RandomAccessFile held = new RandomAccessFile(file.toFile(), "r")) {
			robot.interact(() -> {
				LayoutPersistence persistence = manager(live("root(a[a1])"));

				assertThatThrownBy(() -> persistence.save(file))
						.isInstanceOf(LayoutPersistenceException.class).hasMessageContaining(file.toString());

				assertThat(persistence.lastPath()).isNull();
			});
			assertThat(held.length()).isEqualTo(3);
		}
		assertThat(file).hasContent("old");
		assertThat(files()).containsExactly("layout.json");
	}

	@Test
	void aReadOnlyTargetFailsWithoutLosingTheOldFileOrLeavingATempFile(FxRobot robot) throws IOException {
		Assumptions.assumeTrue(System.getProperty("os.name").toLowerCase().contains("win"),
				"Other systems replace a read-only file, as only the directory has to be writable");
		Path file = dir.resolve("layout.json");
		Files.writeString(file, "old");
		assertThat(file.toFile().setReadOnly()).isTrue();
		try {
			robot.interact(() -> {
				LayoutPersistence persistence = manager(live("root(a[a1])"));

				assertThatThrownBy(() -> persistence.save(file)).isInstanceOf(LayoutPersistenceException.class);
			});
			assertThat(file).hasContent("old");
			assertThat(files()).containsExactly("layout.json");
		} finally {
			file.toFile().setWritable(true);
		}
	}

	@Test
	void loadingDoesNotKeepTheFileOpen(FxRobot robot) {
		robot.interact(() -> {
			Path file = dir.resolve("layout.json");
			LayoutPersistence persistence = manager(live("root(a[a1],b[b1])"));
			save(persistence, file);
			String first = read(file);
			restore(persistence, TestLayoutUtil.snapshot("root(a[a1,a2],b[b1])"));

			load(persistence, file);
			save(persistence, file); // Replacing a file fails on Windows if anything has it open.

			assertThat(read(file)).isEqualTo(first);
			assertThat(files()).containsExactly("layout.json");
		});
	}

	@Test
	void aFileThatCannotBeLoadedChangesNothing(FxRobot robot) throws IOException {
		Path missing = dir.resolve("missing.json");
		Path malformed = dir.resolve("malformed.json");
		Path otherMajor = dir.resolve("other-major.json");
		Files.writeString(malformed, "{ not json");
		robot.interact(() -> {
			Bento bento = live("root(a[a1],b[b1])");
			LayoutPersistence persistence = manager(bento);
			save(persistence, otherMajor);
			try {
				Files.writeString(otherMajor, read(otherMajor).replace("\"major\": 1", "\"major\": 2"));
			} catch (IOException e) {
				throw new AssertionError(e);
			}
			assertThat(read(otherMajor)).contains("\"major\": 2");
			List<String> events = new ArrayList<>();
			bento.events().addEventListener(event -> events.add(event.toString()));

			for (Path file : List.of(missing, malformed, otherMajor))
				assertThatThrownBy(() -> persistence.load(file)).as(file.toString()).isInstanceOf(LayoutPersistenceException.class);

			assertThat(TestLayoutUtil.shape(bento)).isEqualTo("root(a[a1],b[b1])");
			assertThat(events).isEmpty();
			assertThat(persistence.lastPath()).as("only the save").isEqualTo(otherMajor);
		});
	}

	@Test
	void aSnapshotOfAnotherMajorVersionIsRefused(FxRobot robot) {
		robot.interact(() -> {
			Bento bento = live("root(a[a1])");
			LayoutPersistence persistence = manager(bento);
			LayoutSnapshot other = new LayoutSnapshot(new FormatVersion(FormatVersion.CURRENT.major() + 1, 0), TestLayoutUtil.snapshot("root(b[b1])").roots());

			assertThatThrownBy(() -> persistence.restore(other)).isInstanceOf(LayoutPersistenceException.class).hasMessageContaining("version");

			assertThat(TestLayoutUtil.shape(bento)).isEqualTo("root(a[a1])");
		});
	}

	@Test
	void theLastPathIsOnlySetAfterSuccess(FxRobot robot) {
		robot.interact(() -> {
			Path file = dir.resolve("layout.json");
			Path other = dir.resolve("other.json");
			LayoutPersistence persistence = manager(live("root(a[a1])"));
			assertThatThrownBy(persistence::saveNow).isInstanceOf(IllegalStateException.class);
			assertThatThrownBy(() -> persistence.load(file)).isInstanceOf(LayoutPersistenceException.class);
			assertThat(persistence.lastPath()).isNull();

			save(persistence, file);
			assertThat(persistence.lastPath()).isEqualTo(file);

			restore(persistence, TestLayoutUtil.snapshot("root(a[a1,a2])"));
			try {
				persistence.saveNow();
			} catch (LayoutPersistenceException e) {
				throw new AssertionError(e);
			}
			assertThat(read(file)).contains("a2");

			assertThatThrownBy(() -> persistence.save(dir.resolve("nope").resolve("x.json"))).isInstanceOf(LayoutPersistenceException.class);
			assertThat(persistence.lastPath()).isEqualTo(file);

			load(persistence, file);
			save(persistence, other);
			assertThat(persistence.lastPath()).isEqualTo(other);
		});
	}

	@Test
	void everyOperationMustBeOnTheFxThread(FxRobot robot) {
		Bento[] bento = new Bento[1];
		LayoutPersistence[] persistence = new LayoutPersistence[1];
		robot.interact(() -> {
			bento[0] = live("root(a[a1])");
			persistence[0] = manager(bento[0]);
			save(persistence[0], dir.resolve("layout.json"));
		});
		LayoutSnapshot snapshot = TestLayoutUtil.snapshot("root(a[a1])");
		List<org.assertj.core.api.ThrowableAssert.ThrowingCallable> calls = List.of(
				() -> new LayoutPersistence(bento[0], new GsonLayoutCodec(), () -> null),
				persistence[0]::capture,
				() -> persistence[0].restore(snapshot),
				() -> persistence[0].save(dir.resolve("x.json")),
				() -> persistence[0].load(dir.resolve("layout.json")),
				persistence[0]::saveNow);
		for (var call : calls)
			assertThatThrownBy(call).isInstanceOf(IllegalStateException.class).hasMessageContaining("JavaFX application thread");
		assertThat(dir.resolve("x.json")).doesNotExist();
	}

	@Test
	void windowsShownAfterCloseAreNoLongerTracked(FxRobot robot) {
		Bento[] bento = new Bento[1];
		LayoutPersistence[] persistence = new LayoutPersistence[1];
		robot.interact(() -> {
			bento[0] = live("a(x[x1]);b(y[y1])");
			persistence[0] = manager(bento[0]);
			show(bento[0], "a").setMaximized(true);
		});
		WaitForAsyncUtils.waitForFxEvents(); // Maximizing is not done until the toolkit gets to it.
		robot.interact(() -> {
			assertThat(stageOf(bento[0], "a").isMaximized()).isTrue();
			assertThat(window(persistence[0], "a").width()).as("it was seen before it was maximized").isEqualTo(400);

			persistence[0].close();
			show(bento[0], "b").setMaximized(true);
		});
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> {
			assertThat(stageOf(bento[0], "b").isMaximized()).isTrue();
			assertThat(window(persistence[0], "b").width()).as("only the maximized frame is known").isNotEqualTo(400);
		});
	}

	private static WindowData window(LayoutPersistence persistence, String root) {
		return capture(persistence).roots().stream().filter(r -> r.id().equals(root)).findFirst().orElseThrow().window();
	}

	private static Stage stageOf(Bento bento, String root) {
		return (Stage) bento.getRootContainers().stream().filter(r -> r.getIdentifier().equals(root)).findFirst().orElseThrow().getScene().getWindow();
	}

	private Stage show(Bento bento, String root) {
		Stage stage = new Stage();
		stage.setScene(bento.getRootContainers().stream().filter(r -> r.getIdentifier().equals(root)).findFirst().orElseThrow().getScene());
		stage.setX(100);
		stage.setY(100);
		stage.setWidth(400);
		stage.setHeight(300);
		stage.show();
		stages.add(stage);
		return stage;
	}

	private PersistenceHooks noteHooks(LayoutPersistence persistence) {
		return new PersistenceHooks() {
			@Override
			public void saveDockable(Dockable dockable, Attributes.Builder out) {
				Object note = dockable.getProperties().get(NOTE);
				if (note != null)
					out.put(NOTE, note);
			}

			@Override
			public Dockable resolveDockable(String id, DockableData data) {
				Dockable dockable = bentoOf(persistence).dockBuilding().dockable(id);
				String note = data.attributes().getString(NOTE, "");
				if (!note.isEmpty())
					dockable.getProperties().put(NOTE, note);
				return dockable;
			}
		};
	}

	private final java.util.Map<LayoutPersistence, Bento> bentos = new java.util.HashMap<>();

	private Bento bentoOf(LayoutPersistence persistence) {
		return bentos.get(persistence);
	}

	private Bento live(String text) {
		Bento bento = new Bento();
		TestLayoutUtil.build(bento, text);
		return bento;
	}

	private LayoutPersistence manager(Bento bento) {
		LayoutPersistence persistence = new LayoutPersistence(bento, new GsonLayoutCodec(), () -> null);
		managers.add(persistence);
		bentos.put(persistence, bento);
		return persistence;
	}

	private Dockable dockable(LayoutPersistence persistence, String id) {
		return bentoOf(persistence).search().dockable(id).dockable();
	}

	private static LayoutSnapshot capture(LayoutPersistence persistence) {
		try {
			return persistence.capture();
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private static void restore(LayoutPersistence persistence, LayoutSnapshot snapshot) {
		try {
			persistence.restore(snapshot);
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private static void save(LayoutPersistence persistence, Path file) {
		try {
			persistence.save(file);
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private static LoadResult load(LayoutPersistence persistence, Path file) {
		try {
			return persistence.load(file);
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private static String read(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private List<String> files() {
		try (Stream<Path> list = Files.list(dir)) {
			return list.map(p -> p.getFileName().toString()).sorted().toList();
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}
}
