package software.coley.bentofx.persistence;

import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;
import software.coley.bentofx.Bento;
import software.coley.bentofx.control.DragDropStage;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.gson.GsonLayoutCodec;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.util.TestLayoutUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for the autosave of {@link LayoutPersistence}. {@link LayoutPersistence#tick()} is called directly,
 * except in the one test that checks the timer is wired to it.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class LayoutPersistenceAutosaveTest {
	@TempDir
	Path dir;
	private final List<LayoutPersistence> managers = new ArrayList<>();
	private final List<Stage> stages = new ArrayList<>();
	private final List<LayoutPersistenceException> errors = Collections.synchronizedList(new ArrayList<>());
	private final CountingCodec codec = new CountingCodec();
	private Bento bento;
	private LayoutPersistence persistence;
	private Path file;

	@AfterEach
	void cleanUp(FxRobot robot) {
		codec.release.countDown();
		robot.interact(() -> {
			managers.forEach(LayoutPersistence::close);
			stages.forEach(Stage::close);
		});
	}

	@Test
	void anUnchangedLayoutIsNotWritten(FxRobot robot) {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");

			tick();
			tick();

			assertThat(codec.writes.get()).isEqualTo(1);
			assertThat(errors).isEmpty();
		});
	}

	@Test
	void aChangedLayoutIsWrittenAndLoadsBack(FxRobot robot) {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			tick();
			assertThat(codec.writes.get()).isEqualTo(1);

			// Moving a divider raises no event at all.
			bento.getRootContainers().getFirst().setDividerPositions(0.25);
			tick();

			assertThat(codec.writes.get()).isEqualTo(2);
			Bento fresh = new Bento();
			TestLayoutUtil.build(fresh, "root(x[x1])");
			LayoutPersistence other = manager(fresh);
			try {
				other.load(file);
			} catch (LayoutPersistenceException e) {
				throw new AssertionError(e);
			}
			assertThat(fresh.getRootContainers().getFirst().getDividerPositions()[0]).isCloseTo(0.25, org.assertj.core.data.Offset.offset(0.01));
		});
	}

	@Test
	void aChangeMadeDuringAWriteIsPickedUpByTheNextTick(FxRobot robot) {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			int base = codec.writes.get();
			codec.block = true;
			bento.getRootContainers().getFirst().setDividerPositions(0.25);
			persistence.tick();
			awaitStarted();

			bento.getRootContainers().getFirst().setDividerPositions(0.75);
			persistence.tick(); // The write is still running, so this does nothing.
			assertThat(codec.writes.get()).isEqualTo(base);

			codec.block = false;
			codec.release.countDown();
			persistence.awaitWrite();
			assertThat(codec.writes.get()).isEqualTo(base + 1);

			tick();
			persistence.awaitWrite();
			assertThat(codec.writes.get()).isEqualTo(base + 2);
			assertThat(read()).contains("0.75");
		});
	}

	@Test
	void aFailedWriteCallsBackKeepsTheOldFileAndTheNextTickRetries(FxRobot robot) throws IOException {
		robot.interact(() -> start("root(a[a1],b[b1])"));
		String before = Files.readString(file);
		robot.interact(() -> {
			codec.failure = new LayoutPersistenceException("cannot encode");
			bento.getRootContainers().getFirst().setDividerPositions(0.25);
			tick();
		});
		WaitForAsyncUtils.waitForFxEvents(); // The callback is made on the FX thread, and so is after the write.
		assertThat(errors).extracting(Throwable::getMessage).containsExactly("cannot encode");
		assertThat(file).hasContent(before);
		robot.interact(() -> {
			codec.failure = null;
			tick();
			assertThat(codec.writes.get()).isEqualTo(2);
			assertThat(read()).contains("0.25");
		});
		assertThat(files()).containsExactly("layout.json");
	}

	@Test
	void aCodecThatThrowsAnUncheckedExceptionIsReportedToo(FxRobot robot) {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			codec.unchecked = new IllegalStateException("bug");
			bento.getRootContainers().getFirst().setDividerPositions(0.25);
			tick();
		});
		WaitForAsyncUtils.waitForFxEvents();
		assertThat(errors).singleElement().satisfies(e -> assertThat(e).hasMessageContaining("bug"));
	}

	@Test
	void aLayoutThatCannotBeCapturedCallsBackAndWritesNothing(FxRobot robot) {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			int writes = codec.writes.get();
			// A second leaf with the identifier of the first.
			bento.getRootContainers().getFirst().addContainer(bento.dockBuilding().leaf("a"));

			tick();

			assertThat(errors).singleElement().satisfies(e -> assertThat(e).hasMessageContaining("'a'"));
			assertThat(codec.writes.get()).isEqualTo(writes);
		});
	}

	@Test
	void afterASaveOrLoadATickWithNoChangeDoesNotWrite(FxRobot robot) {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			bento.getRootContainers().getFirst().setDividerPositions(0.25);
			save();
			int writes = codec.writes.get();

			tick();
			assertThat(codec.writes.get()).as("after save").isEqualTo(writes);

			try {
				persistence.load(file);
			} catch (LayoutPersistenceException e) {
				throw new AssertionError(e);
			}
			tick();
			assertThat(codec.writes.get()).as("after load").isEqualTo(writes);
		});
	}

	@Test
	void shutdownStopsLaterTicksAndWritesTheFinalStateBeforeReturning(FxRobot robot) {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			bento.getRootContainers().getFirst().setDividerPositions(0.25);

			try {
				persistence.shutdown();
			} catch (LayoutPersistenceException e) {
				throw new AssertionError(e);
			}
			assertThat(read()).contains("0.25");
			int writes = codec.writes.get();

			bento.getRootContainers().getFirst().setDividerPositions(0.75);
			tick();
			persistence.awaitWrite();
			assertThat(codec.writes.get()).isEqualTo(writes);
			assertThatThrownBy(() -> persistence.autosave(Duration.seconds(1), errors::add)).isInstanceOf(IllegalStateException.class);
		});
	}

	@Test
	void shutdownTwiceWritesOnce(FxRobot robot) {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			int writes = codec.writes.get();

			try {
				persistence.shutdown();
				persistence.shutdown();
			} catch (LayoutPersistenceException e) {
				throw new AssertionError(e);
			}

			assertThat(codec.writes.get()).isEqualTo(writes + 1);
		});
	}

	@Test
	void aTickAfterTheTornOffWindowsAreGoneDoesNotOverwriteTheFinalSave(FxRobot robot) {
		robot.interact(() -> {
			start("main(a[a1]);tear(t[t1])");
			DragDropStage tear = new DragDropStage(true);
			tear.setScene(root("tear").getScene());
			tear.show();
			stages.add(tear);
			try {
				persistence.shutdown(); // From the close request, with everything still there.
			} catch (LayoutPersistenceException e) {
				throw new AssertionError(e);
			}
			assertThat(read()).contains("\"tear\"");

			// Then the windows hide, which unregisters their roots, and a late tick happens.
			tear.hide();
			assertThat(bento.getRootContainers()).extracting(DockContainerRootBranch::getIdentifier).containsExactly("main");
			tick();
			persistence.awaitWrite();

			assertThat(read()).contains("\"tear\"");
		});
	}

	@Test
	void anExplicitSaveWaitsForARunningWriteSoTheyNeverOverlap(FxRobot robot) throws Exception {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			codec.block = true;
			bento.getRootContainers().getFirst().setDividerPositions(0.25);
			persistence.tick();
			awaitStarted();
			new Thread(() -> {
				try {
					TimeUnit.MILLISECONDS.sleep(300);
				} catch (InterruptedException ignored) {
				}
				codec.block = false;
				codec.release.countDown();
			}).start();

			long start = System.nanoTime();
			save(); // Blocks until the write that is running is done.

			assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)).isGreaterThanOrEqualTo(250);
			assertThat(codec.maxConcurrent.get()).isEqualTo(1);
		});
	}

	@Test
	void theWriterThreadIsStoppedByShutdownAndNotStartedAgain(FxRobot robot) throws Exception {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			bento.getRootContainers().getFirst().setDividerPositions(0.25);
			tick();
			assertThat(writerThreads()).as("started lazily by the first write").isEqualTo(1);

			try {
				persistence.shutdown();
			} catch (LayoutPersistenceException e) {
				throw new AssertionError(e);
			}
			bento.getRootContainers().getFirst().setDividerPositions(0.75);
			persistence.tick();
		});
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
		while (writerThreads() > 0 && System.nanoTime() < deadline)
			Thread.sleep(20);
		assertThat(writerThreads()).isZero();
	}

	private static long writerThreads() {
		return Thread.getAllStackTraces().keySet().stream()
				.filter(t -> t.getName().equals("bento-layout-autosave") && t.isAlive()).count();
	}

	@Test
	void autosaveNeedsAFileToSaveTo(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1])");
			persistence = manager(bento);

			assertThatThrownBy(() -> persistence.autosave(Duration.seconds(1), errors::add)).isInstanceOf(IllegalStateException.class);
			assertThatThrownBy(() -> {
				start("root(a[a1])");
				persistence.autosave(Duration.ZERO, errors::add);
			}).isInstanceOf(IllegalArgumentException.class);
		});
	}

	@Test
	void theTimerCallsTick(FxRobot robot) throws Exception {
		robot.interact(() -> {
			start("root(a[a1],b[b1])");
			persistence.autosave(Duration.millis(50), errors::add);
			bento.getRootContainers().getFirst().setDividerPositions(0.25);
		});

		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
		boolean written = false;
		while (!written && System.nanoTime() < deadline) {
			Thread.sleep(50);
			written = Files.readString(file).contains("0.25");
		}
		assertThat(written).as("written by the timer").isTrue();
		robot.interact(() -> persistence.stopAutosave());
		assertThat(errors).isEmpty();
	}

	/**
	 * Makes the layout, saves it, and starts autosave. The timer is not set to tick during the test, it only needs a file.
	 */
	private void start(String text) {
		bento = new Bento();
		TestLayoutUtil.build(bento, text);
		persistence = new LayoutPersistence(bento, codec, () -> null);
		managers.add(persistence);
		file = dir.resolve("layout.json");
		save();
		persistence.autosave(Duration.hours(1), errors::add);
	}

	private LayoutPersistence manager(Bento bento) {
		LayoutPersistence manager = new LayoutPersistence(bento, new GsonLayoutCodec(), () -> null);
		managers.add(manager);
		return manager;
	}

	private void save() {
		try {
			persistence.save(file);
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private void awaitStarted() {
		try {
			assertThat(codec.started.await(5, TimeUnit.SECONDS)).as("the write started").isTrue();
		} catch (InterruptedException e) {
			throw new AssertionError(e);
		}
	}

	/** Ticks, and waits for the write it starts. */
	private void tick() {
		persistence.tick();
		persistence.awaitWrite();
	}

	private DockContainerRootBranch root(String id) {
		return bento.getRootContainers().stream().filter(r -> r.getIdentifier().equals(id)).findFirst().orElseThrow();
	}

	private String read() {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private List<String> files() {
		try (var list = Files.list(dir)) {
			return list.map(p -> p.getFileName().toString()).sorted().toList();
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	/**
	 * Gson codec that counts what is written, and can be told to block or fail.
	 */
	private static final class CountingCodec implements LayoutCodec {
		private final GsonLayoutCodec delegate = new GsonLayoutCodec();
		final AtomicInteger writes = new AtomicInteger();
		final AtomicInteger concurrent = new AtomicInteger();
		final AtomicInteger maxConcurrent = new AtomicInteger();
		final CountDownLatch started = new CountDownLatch(1);
		final CountDownLatch release = new CountDownLatch(1);
		volatile boolean block;
		volatile LayoutPersistenceException failure;
		volatile RuntimeException unchecked;

		@Override
		public void write(LayoutSnapshot snapshot, OutputStream out) throws LayoutPersistenceException {
			int now = concurrent.incrementAndGet();
			maxConcurrent.accumulateAndGet(now, Math::max);
			try {
				if (block) {
					started.countDown();
					release.await(10, TimeUnit.SECONDS);
				}
				if (failure != null)
					throw failure;
				if (unchecked != null)
					throw unchecked;
				delegate.write(snapshot, out);
				writes.incrementAndGet();
			} catch (InterruptedException e) {
				throw new AssertionError(e);
			} finally {
				concurrent.decrementAndGet();
			}
		}

		@Override
		public LayoutSnapshot read(InputStream in) throws LayoutPersistenceException {
			return delegate.read(in);
		}
	}
}
