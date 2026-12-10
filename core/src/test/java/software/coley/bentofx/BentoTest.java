package software.coley.bentofx;

import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.control.DragDropStage;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link Bento}.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class BentoTest {
	private Bento bento;
	private DockBuilding builder;
	private DockContainerRootBranch root;
	private DockContainerBranch inner;
	private DockContainerLeaf leafA, leafB, leafC;
	private Dockable a1, b1, c1;
	private Stage stage;

	@AfterEach
	void closeStage(FxRobot robot) {
		if (stage != null)
			robot.interact(stage::close);
	}

	@Test
	void prunesImmediatelyByDefault(FxRobot robot) {
		robot.interact(() -> {
			build();
			leafB.removeDockable(b1);

			// Leaf B is gone, so inner has a single child and is replaced by it.
			assertThat(root.getChildContainers()).containsExactly(leafA, leafC);
			assertThat(leafB.getParentContainer()).isNull();
			assertThat(inner.getParentContainer()).isNull();
		});
	}

	@Test
	void pruningWaitsUntilTheActionCompletes(FxRobot robot) {
		robot.interact(() -> {
			build();

			// While suspended, we remove 'b1' which later, lets leafB get pruned.
			bento.suspendPruning(() -> {
				leafB.removeDockable(b1);
				assertThat(inner.getChildContainers()).containsExactly(leafA, leafB);
				assertThat(root.getChildContainers()).containsExactly(inner, leafC);
			});

			// After the action completes, pruning occurs and leafB is gone.
			assertThat(root.getChildContainers()).containsExactly(leafA, leafC);
		});
	}

	@Test
	void containersThatAreNeededAgainByTheEndAreNotPruned(FxRobot robot) {
		robot.interact(() -> {
			build();

			// While suspended, clear leaves A,B,C, add back to leaves A,B, while leaf C remains empty.
			bento.suspendPruning(() -> {
				leafB.removeDockable(b1);
				leafA.removeDockable(a1);
				leafC.removeDockable(c1);
				leafA.addDockable(c1);
				leafB.addDockable(b1);
			});

			// The layout should be the same as before, except leaf C is now empty.
			assertThat(root.getChildContainers()).containsExactly(inner);
			assertThat(inner.getChildContainers()).containsExactly(leafA, leafB);
			assertThat(leafA.getDockables()).containsExactly(c1);
		});
	}

	@Test
	void everythingThatIsStillUnneededIsPruned(FxRobot robot) {
		robot.interact(() -> {
			build();
			bento.suspendPruning(() -> {
				// Move everything into C.
				leafA.removeDockable(a1);
				leafB.removeDockable(b1);
				leafC.addDockable(a1);
				leafC.addDockable(b1);
			});

			// Only leaf C remains, and it has all the dockables.
			assertThat(root.getChildContainers()).containsExactly(leafC);
			assertThat(inner.getParentContainer()).isNull();
			assertThat(leafC.getDockables()).containsExactly(c1, a1, b1);
		});
	}

	@Test
	void singleChildBranchIsOnlySimplifiedIfItStillHasOneChildAtTheEnd(FxRobot robot) {
		robot.interact(() -> {
			build();

			// Create a new leaf 'D' to be added next to 'A' in the inner branch.
			// Leaf 'B' is removed, so inner has both 'A' and 'D' at the end, so it is not simplified.
			DockContainerLeaf leafD = builder.leaf("leafD");
			bento.suspendPruning(() -> {
				inner.removeContainer(leafB);
				inner.addContainer(leafD);
				leafD.addDockable(builder.dockable("d1"));
				assertThat(root.getChildContainers()).containsExactly(inner, leafC);
			});

			// After suspension is over, simplification while 'inner' could
			// have been simplified is not done because it later gets another leaf added to it, putting it back to two children.
			assertThat(root.getChildContainers()).containsExactly(inner, leafC);
			assertThat(inner.getChildContainers()).containsExactly(leafA, leafD);
		});
	}

	/**
	 * Moving the last dockable of a leaf into a new split of another leaf prunes the emptied leaf,
	 * and leaves the rest of the layout intact.
	 */
	@Test
	void splittingALeafWithTheLastDockableOfAnotherLeaf(FxRobot robot) {
		robot.interact(() -> {
			build();

			// Let leafB end in a prunable state, and add replace leafC with a new container.
			DockContainerBranch split = builder.branch("split");
			bento.suspendPruning(() -> {
				leafB.removeDockable(b1);

				DockContainerLeaf dropped = builder.leaf("dropped");
				dropped.addDockable(b1);

				root.replaceContainer(leafC, split);

				split.addContainer(leafC);
				split.addContainer(dropped);
			});

			// Leaf B was emptied and pruned, so inner is simplified into leaf A.
			// Leaf C got replaced with the new split container.
			assertThat(root.getChildContainers()).containsExactly(leafA, split);
			assertThat(split.getChildContainers()).extracting(Identifiable::getIdentifier).containsExactly("leafC", "dropped");
			assertThat(leafB.getParentContainer()).isNull();
		});
	}

	@Test
	void containersThatDoNotPruneWhenEmptyAreKept(FxRobot robot) {
		robot.interact(() -> {
			build();

			// Don't prune after suspension ends even though leafB is emptied when the leaf is set to not be pruned.
			leafB.setPruneWhenEmpty(false);
			bento.suspendPruning(() -> leafB.removeDockable(b1));
			assertThat(inner.getChildContainers()).containsExactly(leafA, leafB);
		});
	}

	@Test
	void nestedSuspensionsPruneWhenTheOutermostCompletes(FxRobot robot) {
		robot.interact(() -> {
			build();
			bento.suspendPruning(() -> {
				// Make leafB prunable.
				bento.suspendPruning(() -> leafB.removeDockable(b1));

				// Not done yet.
				assertThat(inner.getChildContainers()).containsExactly(leafA, leafB);
			});

			// Suspension done, now B should be pruned.
			assertThat(root.getChildContainers()).containsExactly(leafA, leafC);
		});
	}

	@Test
	void pruningResumesWhenTheActionFails(FxRobot robot) {
		robot.interact(() -> {
			build();

			// Even if the action throws an exception, pruning should resume and the layout should be pruned.
			assertThatThrownBy(() -> bento.suspendPruning(() -> {
				leafB.removeDockable(b1);
				throw new IllegalStateException("expected");
			})).isInstanceOf(IllegalStateException.class);

			// B should be gone.
			assertThat(root.getChildContainers()).containsExactly(leafA, leafC);

			// And if we make more changes, it should also follow pruning rules.
			leafA.removeDockable(a1);
			assertThat(root.getChildContainers()).containsExactly(leafC);
		});
	}

	/**
	 * Emptying the root of a window removes the window. When the window is about to get new content that
	 * is not wanted.
	 */
	@Test
	void windowIsKeptOpenIfItIsGivenNewContentBeforeTheActionCompletes(FxRobot robot) {
		DragDropStage[] windows = new DragDropStage[2];
		Dockable[] extra = new Dockable[1];


		robot.interact(() -> {
			build();

			// Create a window with a single leaf.
			windows[0] = bento.stageBuilding().newStageForDockable(null, builder.dockable("w1"), 300, 300);
			windows[0].show();
			extra[0] = builder.dockable("w2");
			DockContainerLeaf windowLeaf = (DockContainerLeaf) ((DockContainerBranch) windows[0].getScene().getRoot()).getChildContainers().getFirst();
			Dockable first = windowLeaf.getDockables().getFirst();

			// While suspended, we remove the last dockable from the leaf, which would normally close the window.
			// But we add a new dockable to the leaf before the action completes, so the window should remain open.
			bento.suspendPruning(() -> {
				windowLeaf.removeDockable(first);
				windowLeaf.addDockable(extra[0]);
			});

			// Should still be showing.
			assertThat(windows[0].isShowing()).isTrue();
		});
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> windows[0].close());
	}

	@Test
	void windowIsClosedIfItIsStillEmptyWhenTheActionCompletes(FxRobot robot) {
		DragDropStage[] windows = new DragDropStage[1];
		robot.interact(() -> {
			build();

			// Create a window with a single leaf.
			windows[0] = bento.stageBuilding().newStageForDockable(null, builder.dockable("w1"), 300, 300);
			windows[0].show();
			DockContainerLeaf windowLeaf = (DockContainerLeaf) ((DockContainerBranch) windows[0].getScene().getRoot()).getChildContainers().getFirst();
			Dockable first = windowLeaf.getDockables().getFirst();

			// While suspended, we remove the last dockable from the leaf.
			// Nothing is added back, so the window should close when the action completes.
			bento.suspendPruning(() -> {
				windowLeaf.removeDockable(first);
				assertThat(windows[0].isShowing()).isTrue();
			});
			assertThat(windows[0].isShowing()).isFalse();
		});
	}

	/**
	 * <pre>
	 * root
	 *  +- inner
	 *  |   +- leafA (a1)
	 *  |   \- leafB (b1)
	 *  \- leafC (c1)
	 * </pre>
	 */
	private void build() {
		bento = new Bento();
		builder = bento.dockBuilding();
		root = builder.root("root");
		inner = builder.branch("inner");
		leafA = builder.leaf("leafA");
		leafB = builder.leaf("leafB");
		leafC = builder.leaf("leafC");
		root.addContainers(inner, leafC);
		inner.addContainers(leafA, leafB);
		a1 = builder.dockable("a1");
		b1 = builder.dockable("b1");
		c1 = builder.dockable("c1");
		leafA.addDockable(a1);
		leafB.addDockable(b1);
		leafC.addDockable(c1);
	}
}
