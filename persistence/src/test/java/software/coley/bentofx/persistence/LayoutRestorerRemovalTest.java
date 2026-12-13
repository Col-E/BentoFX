package software.coley.bentofx.persistence;

import javafx.scene.Scene;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import software.coley.bentofx.Bento;
import software.coley.bentofx.control.DragDropStage;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.event.DockEvent;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.util.TestLayoutUtil;
import software.coley.bentofx.persistence.util.TestRestore;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for what {@link LayoutRestorer} removes, and the events it fires around a restoration.
 * Layouts are written as text, see {@link TestLayoutUtil}.
 *
 * @see LayoutRestorerTest
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class LayoutRestorerRemovalTest {
	private static final PersistenceHooks NO_HOOKS = new PersistenceHooks() {};
	private final List<Stage> stages = new ArrayList<>();
	private Bento bento;

	@AfterEach
	void closeStages(FxRobot robot) {
		robot.interact(() -> stages.forEach(Stage::close));
	}

	@Test
	void eventsAreBracketedAroundTheChanges(FxRobot robot) {
		robot.interact(() -> {
			live("root(a[a1,a2],b[b1])");
			List<String> events = recordEvents();

			restore("root(a[a2,a1,a3])");

			assertThat(events).first().isEqualTo("LayoutRestoring");
			assertThat(events).last().isEqualTo("LayoutRestored");
			assertThat(events.subList(1, events.size() - 1)).isNotEmpty()
					.doesNotContain("LayoutRestoring", "LayoutRestored").contains("DockableClosing");
		});
	}

	@Test
	void aLoadThatFailsPartWayStillEndsTheBracket(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1],b[b1])").getFirst();
			List<String> events = recordEvents();
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public Dockable resolveDockable(String id, DockableData data) {
					throw new IllegalStateException("boom");
				}
			};

			assertThatThrownBy(() -> TestRestore.restore(bento, TestLayoutUtil.snapshot("root(b[b1],a[a1,gone])"), hooks))
					.isInstanceOf(LayoutPersistenceException.class);

			assertThat(events).first().isEqualTo("LayoutRestoring");
			assertThat(events).last().isEqualTo("LayoutRestored");
			assertThat(TestLayoutUtil.shape(root)).as("partly restored, not rolled back").isEqualTo("root(b[b1],a[a1])");
		});
	}

	@Test
	void aLoadThatIsRefusedFiresNoEvents(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			DockContainerRootBranch root = bento.dockBuilding().root("root");
			for (String id : List.of("a", "a")) {
				DockContainerLeaf leaf = bento.dockBuilding().leaf(id);
				leaf.addDockable(bento.dockBuilding().dockable(id + root.getChildContainers().size()));
				root.addContainer(leaf);
			}
			new Scene(root, 800, 600);
			List<String> events = recordEvents();

			assertThatThrownBy(() -> TestRestore.restore(bento, TestLayoutUtil.snapshot("root(a[a0])"), NO_HOOKS))
					.isInstanceOf(LayoutPersistenceException.class);

			assertThat(events).isEmpty();
		});
	}

	@Test
	void restoredIsFiredAfterPruningIsDone(FxRobot robot) {
		robot.interact(() -> {
			// Moving a1 out of L leaves L empty, and X with one child. Both are pruned when the load ends.
			DockContainerRootBranch root = live("root(X(L[a1],M[m1]),N[n1])").getFirst();
			List<String> seen = new ArrayList<>();
			bento.events().addEventListener(event -> {
				if (event instanceof DockEvent.LayoutRestored)
					seen.add(TestLayoutUtil.shape(root));
			});

			restore("root(X(L[],M[m1,a1]),N[n1])");

			assertThat(seen).as("L is gone, and X is replaced by its only child").containsExactly("root(M[m1,a1],N[n1])");
		});
	}

	@Test
	void anOmittedDockableIsClosedEvenWhenItCannotBe(FxRobot robot) {
		robot.interact(() -> {
			live("root(a[keep,fixed,vetoed,plain])");
			dockable("fixed").setClosable(false);
			List<String> listenerRan = new ArrayList<>();
			List<String> closing = new ArrayList<>();
			for (String id : List.of("fixed", "vetoed", "plain"))
				dockable(id).addCloseListener((path, dockable) -> listenerRan.add(id));
			bento.events().addEventListener(event -> {
				if (event instanceof DockEvent.DockableClosing closingEvent) {
					closing.add(closingEvent.dockable().getIdentifier());
					if (closingEvent.dockable().getIdentifier().equals("vetoed"))
						closingEvent.cancel();
				}
			});

			LoadResult result = restore("root(a[keep])");

			assertThat(TestLayoutUtil.shape(bento)).isEqualTo("root(a[keep])");
			assertThat(listenerRan).containsExactlyInAnyOrder("fixed", "vetoed", "plain");
			assertThat(closing).containsExactly("fixed", "vetoed", "plain");
			assertThat(result.removed()).containsExactly("fixed", "vetoed", "plain");
			assertThat(result.reused()).containsExactly("keep");
		});
	}

	@Test
	void anOmittedContainerIsRemovedEvenWhenItDoesNotPrune(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1],b[b1],c[c1])").getFirst();
			((DockContainerLeaf) container("b")).setPruneWhenEmpty(false);
			((DockContainerLeaf) container("c")).setPruneWhenEmpty(false);

			LoadResult result = restore("root(a[a1],c[c1])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[a1],c[c1])");
			assertThat(result.removed()).containsExactly("b1", "b");
		});
	}

	@Test
	void anOmittedBranchTakesEverythingInItWithIt(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1],X(Y(y[y1,y2]),z[z1]))").getFirst();
			((DockContainerBranch) container("X")).setPruneWhenEmpty(false);
			((DockContainerBranch) container("Y")).setPruneWhenEmpty(false);
			List<String> closed = new ArrayList<>();
			bento.events().addEventListener(event -> {
				if (event instanceof DockEvent.DockableClosing closing)
					closed.add(closing.dockable().getIdentifier());
			});

			LoadResult result = restore("root(a[a1])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[a1])");
			assertThat(closed).containsExactly("y1", "y2", "z1");
			assertThat(result.removed()).containsExactly("y1", "y2", "z1", "X", "Y", "y", "z");
		});
	}

	@Test
	void aMentionedDockableInAnOmittedContainerIsMovedNotClosed(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1],X(b[b1,b2]))").getFirst();
			Dockable b1 = dockable("b1");
			List<String> closed = new ArrayList<>();
			b1.addCloseListener((path, dockable) -> closed.add("b1"));

			LoadResult result = restore("root(a[a1,b1])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[a1,b1])");
			assertThat(dockable("b1")).isSameAs(b1);
			assertThat(closed).isEmpty();
			assertThat(result.removed()).containsExactly("b2", "X", "b");
		});
	}

	@Test
	void aRootOfTheApplicationThatIsOmittedIsEmptiedButKept(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1]);other(b[b1],X(c[c1]))").getFirst();
			DockContainerRootBranch other = (DockContainerRootBranch) container("other");
			Scene scene = other.getScene();
			((DockContainerLeaf) container("b")).setPruneWhenEmpty(false);

			LoadResult result = restore("root(a[a1])");

			assertThat(TestLayoutUtil.shape(other)).isEqualTo("other()");
			assertThat(other.getScene()).isSameAs(scene);
			assertThat(scene.getRoot()).isSameAs(other);
			assertThat(bento.getRootContainers()).contains(root, other);
			assertThat(result.removed()).containsExactly("b1", "c1", "b", "X", "c");
		});
	}

	@Test
	void aRootInALibraryWindowThatIsOmittedIsClosed(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1]);other(b[b1])").getFirst();
			DockContainerRootBranch other = (DockContainerRootBranch) container("other");
			DragDropStage stage = new DragDropStage(true);
			stage.setScene(other.getScene());
			stage.show();
			stages.add(stage);
			dockable("b1").setClosable(false); // A close request would be stopped by this

			LoadResult result = restore("root(a[a1])");

			assertThat(stage.isShowing()).isFalse();
			assertThat(bento.getRootContainers()).containsExactly(root);
			assertThat(result.removed()).containsExactly("b1", "other", "b");
		});
	}

	@Test
	void aCloseListenerThatRemovesOtherDockablesDoesNotBreakTheLoop(FxRobot robot) {
		robot.interact(() -> {
			live("root(a[a1,a2,a3,a4])");
			// Closing a2 also closes a3, which is later in the list of dockables to close.
			dockable("a2").addCloseListener((path, dockable) -> dockable.getContainer().removeDockable(dockable("a3")));

			LoadResult result = restore("root(a[a1])");

			assertThat(TestLayoutUtil.shape(bento)).isEqualTo("root(a[a1])");
			assertThat(result.removed()).as("a3 was not closed by the load").containsExactly("a2", "a4");
		});
	}

	@Test
	void theResultListsExactlyTheOmittedIds(FxRobot robot) {
		robot.interact(() -> {
			live("root(a[a1,a2],b[b1],c[c1])");

			LoadResult result = restore("root(a[a2],n[a1])");

			assertThat(result.removed()).containsExactly("b1", "c1", "b", "c");
		});
	}

	private List<DockContainerRootBranch> live(String text) {
		bento = new Bento();
		return TestLayoutUtil.build(bento, text);
	}

	private List<String> recordEvents() {
		List<String> events = new ArrayList<>();
		bento.events().addEventListener(event -> events.add(event.getClass().getSimpleName()));
		return events;
	}

	private LoadResult restore(String text) {
		try {
			return TestRestore.restore(bento, TestLayoutUtil.snapshot(text), NO_HOOKS);
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private DockContainer container(String id) {
		return bento.search().container(id).tailContainer();
	}

	private Dockable dockable(String id) {
		return bento.search().dockable(id).dockable();
	}
}
