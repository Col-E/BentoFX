package software.coley.bentofx.persistence;

import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;
import software.coley.bentofx.Bento;
import software.coley.bentofx.control.DragDropStage;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.RootData;
import software.coley.bentofx.persistence.model.WindowData;
import software.coley.bentofx.persistence.util.TestLayoutUtil;
import software.coley.bentofx.util.BentoUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for the windows {@link LayoutRestorer} makes and applies state to.
 * Layouts are written as text, see {@link TestLayoutUtil}.
 *
 * @see LayoutRestorerTest
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class LayoutRestorerWindowTest {
	private static final PersistenceHooks NO_HOOKS = new PersistenceHooks() {};
	private final WindowStates windows = new WindowStates();
	private Bento bento;
	private Stage main;

	@AfterEach
	void closeWindows(FxRobot robot) {
		robot.interact(() -> {
			new ArrayList<>(Window.getWindows()).forEach(Window::hide);
			windows.close();
		});
	}

	@Test
	void aRootThatIsNotLiveGetsAWindowWithTheSavedBoundsAndTree(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1])");
			LayoutSnapshot snapshot = withWindows(TestLayoutUtil.snapshot("main(a[a1]);tear(t[t1,t2],u[u1])"),
					Map.of("main", window(50, 60, 500, 400), "tear", window(120, 130, 410, 310)));

			LoadResult result = restore(snapshot);

			DockContainerRootBranch tear = root("tear");
			assertThat(TestLayoutUtil.shape(tear)).isEqualTo("tear(t[t1,t2],u[u1])");
			assertThat(tear.getScene().getWindow()).isInstanceOf(DragDropStage.class);
			Stage stage = (Stage) tear.getScene().getWindow();
			assertThat(stage.isShowing()).isTrue();
			assertThat(bounds(stage)).isEqualTo(new Rectangle2D(120, 130, 410, 310));
			assertThat(bounds(main)).as("the application's window gets its saved state too").isEqualTo(new Rectangle2D(50, 60, 500, 400));
			assertThat(result.created()).contains("tear");
			assertThat(result.warnings()).isEmpty();
		});
	}

	@Test
	void theWindowIsOwnedByTheWindowOfTheSuppliedScene(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1])");

			restore(withWindows(TestLayoutUtil.snapshot("main(a[a1]);tear(t[t1])"), Map.of("tear", window(120, 130, 410, 310))));

			assertThat(((Stage) root("tear").getScene().getWindow()).getOwner()).isSameAs(main);
		});
	}

	@Test
	void aMissingOwnerSceneStillLoadsWithAWarning(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1])");
			LayoutSnapshot snapshot = withWindows(TestLayoutUtil.snapshot("main(a[a1]);tear(t[t1]);other(o[o1])"),
					Map.of("tear", window(120, 130, 410, 310), "other", window(220, 230, 410, 310)));

			for (Supplier<Scene> missing : List.<Supplier<Scene>>of(() -> null, () -> new Scene(new javafx.scene.layout.Region()))) {
				LoadResult result = restore(snapshot, NO_HOOKS, missing);

				assertThat(((Stage) root("tear").getScene().getWindow()).getOwner()).isNull();
				assertThat(((Stage) root("tear").getScene().getWindow()).isShowing()).isTrue();
				assertThat(result.warnings()).as("once, not for each window").singleElement().asString().contains("owner");

				// Back to how it was for the other supplier.
				restore(TestLayoutUtil.snapshot("main(a[a1])"));
			}
		});
	}

	@Test
	void aWindowThatIsNotInTheSnapshotIsStillGivenOneWhenTheHookDropsTheState(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1])");
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public RootData beforeApply(DockContainerRootBranch container, RootData data) {
					return data.withWindow(null);
				}
			};
			Rectangle2D before = bounds(main);

			restore(withWindows(TestLayoutUtil.snapshot("main(a[a1]);tear(t[t1])"),
					Map.of("main", window(50, 60, 500, 400), "tear", window(120, 130, 410, 310))), hooks, () -> main.getScene());

			assertThat(bounds(main)).as("left alone").isEqualTo(before);
			Stage stage = (Stage) root("tear").getScene().getWindow();
			assertThat(stage.isShowing()).isTrue();
			assertThat(bounds(stage)).as("no state to take from").isNotEqualTo(new Rectangle2D(120, 130, 410, 310));
		});
	}

	@Test
	void theHookIsGivenTheLiveRootAndTheSavedData(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1])");
			List<String> asked = new ArrayList<>();
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public RootData beforeApply(DockContainerRootBranch container, RootData data) {
					asked.add(container.getIdentifier() + ":" + data.id() + ":" + TestLayoutUtil.shape(container));
					return data;
				}
			};

			restore(TestLayoutUtil.snapshot("main(a[a1]);tear(t[t1])"), hooks, () -> main.getScene());

			assertThat(asked).containsExactly("main:main:main(a[a1])", "tear:tear:tear(t[t1])");
		});
	}

	@Test
	void aSecondLoadReusesTheWindowTheFirstMade(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1])");
			LayoutSnapshot snapshot = withWindows(TestLayoutUtil.snapshot("main(a[a1]);tear(t[t1])"),
					Map.of("tear", window(120, 130, 410, 310)));
			restore(snapshot);
			DockContainerRootBranch first = root("tear");
			Window firstWindow = first.getScene().getWindow();
			firstWindow.setX(300);

			LoadResult result = restore(snapshot);

			assertThat(bento.getRootContainers()).hasSize(2);
			assertThat(root("tear")).isSameAs(first);
			assertThat(root("tear").getScene().getWindow()).isSameAs(firstWindow);
			assertThat(firstWindow.getX()).as("the saved state is applied to it").isEqualTo(120);
			assertThat(result.created()).doesNotContain("tear");
			assertThat(Window.getWindows().stream().filter(DragDropStage.class::isInstance).filter(Window::isShowing)).hasSize(1);
		});
	}

	@Test
	void aFailedLoadLeavesNoRegisteredRootForAWindowThatWasNotShown(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1])");
			List<Stage> made = new ArrayList<>();
			bento.stageBuilding().setStageFactory(source -> {
				DragDropStage stage = new DragDropStage(true);
				made.add(stage);
				return stage;
			});
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public Dockable resolveDockable(String id, software.coley.bentofx.persistence.model.DockableData data) {
					if (id.equals("gone"))
						throw new IllegalStateException("boom");
					return null;
				}
			};
			// tear is made and given its window before zzz fails.
			LayoutSnapshot snapshot = withWindows(TestLayoutUtil.snapshot("main(a[a1]);tear(t[t1]);zzz(z[gone])"),
					Map.of("tear", window(120, 130, 410, 310)));

			assertThatThrownBy(() -> restore(snapshot, hooks, () -> main.getScene())).hasCauseInstanceOf(LayoutPersistenceException.class).hasRootCauseMessage("boom");

			assertThat(made).hasSize(1);
			assertThat(made.getFirst().isShowing()).isFalse();
			assertThat(bento.getRootContainers()).extracting(DockContainerRootBranch::getIdentifier).containsExactly("main");
		});
	}

	@Test
	void aWindowIsConfiguredBeforeItIsFirstShown(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1])");
			Map<String, String> seenWhenShown = new java.util.HashMap<>();
			bento.stageBuilding().setStageFactory(source -> {
				DragDropStage stage = new DragDropStage(true);
				stage.showingProperty().addListener((obs, was, now) -> {
					if (now)
						seenWhenShown.put(((DockContainerRootBranch) stage.getScene().getRoot()).getIdentifier(),
								stage.isMaximized() ? "maximized" : bounds(stage).toString());
				});
				return stage;
			});

			restore(withWindows(TestLayoutUtil.snapshot("main(a[a1]);tear(t[t1]);big(b[b1])"),
					Map.of("tear", window(120, 130, 410, 310), "big", new WindowData(120, 130, 410, 310, true, null))));

			assertThat(seenWhenShown).containsEntry("tear", new Rectangle2D(120, 130, 410, 310).toString())
					.containsEntry("big", "maximized");
		});
	}

	@Test
	void aDockableMovedOutOfALibraryWindowClosesItButNotAnApplicationWindow(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1]);old(o[o1]);keep(k[k1])");
			DragDropStage oldStage = new DragDropStage(true);
			oldStage.setScene(root("old").getScene());
			oldStage.show();
			Stage keepStage = new Stage();
			keepStage.setScene(root("keep").getScene());
			keepStage.show();
			Dockable o1 = bento.search().dockable("o1").dockable();
			Dockable k1 = bento.search().dockable("k1").dockable();

			restore(withWindows(TestLayoutUtil.snapshot("main(a[a1]);keep(j[]);tear(t[o1,k1])"), Map.of("tear", window(120, 130, 410, 310))));

			assertThat(oldStage.isShowing()).isFalse();
			assertThat(bento.getRootContainers()).extracting(DockContainerRootBranch::getIdentifier).containsExactlyInAnyOrder("main", "keep", "tear");
			assertThat(keepStage.isShowing()).isTrue();
			assertThat(TestLayoutUtil.shape(root("keep"))).isEqualTo("keep(j[])");
			assertThat(TestLayoutUtil.shape(root("tear"))).isEqualTo("tear(t[o1,k1])");
			assertThat(bento.search().dockable("o1").dockable()).isSameAs(o1);
			assertThat(bento.search().dockable("k1").dockable()).isSameAs(k1);
		});
	}

	@Test
	void aWindowOffEveryScreenEndsUpOnOne(FxRobot robot) {
		robot.interact(() -> {
			live("main(a[a1])");

			restore(withWindows(TestLayoutUtil.snapshot("main(a[a1]);tear(t[t1])"), Map.of("tear", window(-90000, -90000, 410, 310))));

			Rectangle2D stage = bounds(root("tear").getScene().getWindow());
			assertThat(BentoUtils.getScreenBounds()).anyMatch(screen -> screen.contains(stage));
		});
	}

	@Test
	void aLayoutWithSeveralWindowsRestoresIntoAFreshInstanceWithTheSameCapture(FxRobot robot) {
		LayoutSnapshot[] saved = new LayoutSnapshot[1];
		robot.interact(() -> {
			live("main(a[a1,a2],b[b1]);tear(t[t1]);other(o[o1],p[p1])");
			show(root("tear"), true);
			show(root("other"), true);
			place(main, 40, 50, 600, 450);
			place(root("tear").getScene().getWindow(), 100, 110, 420, 320);
			place(root("other").getScene().getWindow(), 200, 210, 430, 330);
		});
		// Some saved values are what the layout last measured, so let it settle before they are read.
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> {
			saved[0] = capture();
			assertThat(saved[0].roots()).hasSize(3);
			new ArrayList<>(Window.getWindows()).forEach(Window::hide);

			live("main(x[x1])");
		});
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> restore(saved[0]));
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> assertThat(capture()).isEqualTo(saved[0]));
	}

	private static void place(Window window, double x, double y, double width, double height) {
		window.setX(x);
		window.setY(y);
		window.setWidth(width);
		window.setHeight(height);
	}

	@Test
	void dividerPositionsSurviveARestoreIntoAShownWindowThatIsResized(FxRobot robot) {
		// JavaFX ignores a divider position equal to the one the divider has, if its split pane has its children
		// changed and its size changed before the next layout. 0.5 is what a new divider has, and so is a common one.
		robot.interact(() -> {
			live("main(x[x1])");
			main.show();
		});
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> {
			LayoutSnapshot snapshot = TestLayoutUtil.edit("main(a[a1],b[b1,b2],c[c1])")
					.branch("main", b -> b.withDividerPositions(List.of(0.5, 0.75))).get();
			restore(withWindows(snapshot, Map.of("main", window(40, 50, 600, 450))));
		});
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> {
			assertThat(main.getWidth()).isEqualTo(600);
			assertThat(root("main").getDividerPositions()).containsExactly(new double[]{0.5, 0.75}, org.assertj.core.data.Offset.offset(0.01));
		});
	}

	private LayoutSnapshot capture() {
		try {
			return LayoutCapture.capture(bento, NO_HOOKS, windows);
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	/**
	 * Makes the live layout, with the root {@code main} in the application's window.
	 */
	private void live(String text) {
		bento = new Bento();
		TestLayoutUtil.build(bento, text);
		main = show(root("main"), false);
	}

	private Stage show(DockContainerRootBranch root, boolean library) {
		Stage stage = library ? new DragDropStage(true) : new Stage();
		stage.setScene(root.getScene());
		stage.show();
		return stage;
	}

	private DockContainerRootBranch root(String id) {
		return bento.getRootContainers().stream().filter(r -> r.getIdentifier().equals(id)).findFirst().orElseThrow();
	}

	private static WindowData window(double x, double y, double width, double height) {
		return new WindowData(x, y, width, height, false, null);
	}

	private static Rectangle2D bounds(Window window) {
		return new Rectangle2D(window.getX(), window.getY(), window.getWidth(), window.getHeight());
	}

	private static LayoutSnapshot withWindows(LayoutSnapshot snapshot, Map<String, WindowData> states) {
		return new LayoutSnapshot(snapshot.version(), snapshot.roots().stream()
				.map(root -> root.withWindow(states.get(root.id()))).toList());
	}

	private LoadResult restore(LayoutSnapshot snapshot) {
		return restore(snapshot, NO_HOOKS, () -> main.getScene());
	}

	private LoadResult restore(LayoutSnapshot snapshot, PersistenceHooks hooks, Supplier<Scene> owner) {
		try {
			return LayoutRestorer.restore(bento, snapshot, hooks, windows, owner);
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}
}
