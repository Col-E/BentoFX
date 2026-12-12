package software.coley.bentofx.layout.container;

import javafx.geometry.Orientation;
import javafx.geometry.Side;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;
import software.coley.bentofx.Bento;
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.event.DockEvent;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

/**
 * Tests for {@link DockContainerLeaf}.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class DockContainerLeafTest {
	private static final String LEAF_ID = "leaf-toggle-collapse";

	@Test
	void toggleCollapseReturnsFalseRatherThanThrowingWhenLeafHasNoParent(final FxRobot robot) {
		robot.interact(() -> {
			Bento bento = new Bento();
			DockBuilding dockBuilding = bento.dockBuilding();
			DockContainerLeaf leaf = dockBuilding.leaf(LEAF_ID);

			// The leaf has no parent, so it cannot be collapsed.
			assertThat(leaf.toggleCollapse(null))
					.describedAs("toggleCollapse result for an unparented leaf")
					.isFalse();
		});
	}

	/**
	 * Sizes of a leaf when it is collapsed and expanded again.
	 */
	@Nested
	class UncollapsedSize {
		private static final double WINDOW_SIZE = 600;
		private DockContainerRootBranch root;
		private DockContainerLeaf main;
		private DockContainerLeaf tools;
		private Stage stage;

		@AfterEach
		void closeStage(FxRobot robot) {
			if (stage != null)
				robot.interact(stage::close);
		}

		@Test
		void sizeSetAfterCollapsingBeforeLayoutIsRestored(FxRobot robot) {
			// Collapse, then assign a size.
			robot.interact(() -> {
				build();
				root.setContainerCollapsed(tools, true);
				tools.setUncollapsedSize(200);
			});
			show(robot);
			assertThat(tools.isCollapsed()).isTrue();

			// Uncollapse, and the size should be what was set while collapsed.
			robot.interact(() -> root.setContainerCollapsed(tools, false));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(tools.isCollapsed()).isFalse();
			assertThat(tools.getHeight()).isCloseTo(200, offset(3.0));
		}

		@Test
		void sizeSetBeforeCollapsingBeforeLayoutIsRestored(FxRobot robot) {
			// Same idea as the previous test, but the size is set before collapsing.
			robot.interact(() -> {
				build();
				tools.setUncollapsedSize(200);
				root.setContainerCollapsed(tools, true);
			});
			show(robot);

			robot.interact(() -> root.setContainerCollapsed(tools, false));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(tools.getHeight()).isCloseTo(200, offset(3.0));
		}

		@Test
		void sizeRequestedBeforeCollapsingBeforeLayoutIsRestored(FxRobot robot) {
			// Another variation of the previous two tests, but this time the size is set while expanded, then collapsed.
			robot.interact(() -> {
				build();
				root.setContainerSizePx(tools, 200);
				root.setContainerCollapsed(tools, true);
			});
			show(robot);
			assertThat(tools.isCollapsed()).isTrue();
			assertThat(tools.getUncollapsedSize()).isEqualTo(200);

			robot.interact(() -> root.setContainerCollapsed(tools, false));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(tools.getHeight()).isCloseTo(200, offset(3.0));
		}

		@Test
		void unknownSizeFallsBackToShareOfParent(FxRobot robot) {
			// The leaf never had a size set, so it should fall back to a usable share of the parent when uncollapsed.
			robot.interact(() -> {
				build();
				root.setContainerCollapsed(tools, true);
			});
			show(robot);
			assertThat(tools.getUncollapsedSize()).isNaN();

			robot.interact(() -> root.setContainerCollapsed(tools, false));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(tools.getHeight()).isCloseTo(WINDOW_SIZE * 0.3, offset(5.0));
		}

		@Test
		void sizeFromLiveLayoutIsRestored(FxRobot robot) {
			robot.interact(this::build);
			show(robot);
			
			// Set the size of the leaf, and verify that it is applied.
			robot.interact(() -> root.setContainerSizePx(tools, 150));
			WaitForAsyncUtils.waitForFxEvents();
			double expanded = tools.getHeight();
			assertThat(expanded).isCloseTo(150, offset(3.0));
			assertThat(tools.getUncollapsedSize()).isEqualTo(expanded);

			// Collapse the leaf
			robot.interact(() -> root.setContainerCollapsed(tools, true));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(tools.getHeight()).isLessThan(expanded);
			assertThat(tools.getUncollapsedSize()).isEqualTo(expanded);

			// Uncollapse the leaf, and verify that it restores to the previous size.
			robot.interact(() -> root.setContainerCollapsed(tools, false));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(tools.getHeight()).isCloseTo(expanded, offset(3.0));
		}

		@Test
		void sizingACollapsedContainerUpdatesTheRestoredSize(FxRobot robot) {
			robot.interact(this::build);
			show(robot);
			
			// Collapse the leaf, and record its collapsed size.
			robot.interact(() -> root.setContainerCollapsed(tools, true));
			WaitForAsyncUtils.waitForFxEvents();
			double collapsedHeight = tools.getHeight();

			// Request a new size for the leaf while it is collapsed.
			robot.interact(() -> assertThat(root.setContainerSizePx(tools, 220)).isTrue());
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(tools.getHeight()).isCloseTo(collapsedHeight, offset(1.0));

			// Uncollapse the leaf, and verify that it restores to the new size.
			robot.interact(() -> root.setContainerCollapsed(tools, false));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(tools.getHeight()).isCloseTo(220, offset(3.0));
		}

		/**
		 * A remembered size applies to one uncollapse only, a later collapse remembers the new size.
		 */
		@Test
		void rememberedSizeIsNotReusedAfterUncollapsing(FxRobot robot) {
			// Collapse the leaf, and set a size for it.
			robot.interact(() -> {
				build();
				root.setContainerCollapsed(tools, true);
				tools.setUncollapsedSize(200);
			});
			show(robot);
			
			// Uncollapse the leaf, then set a new size for it.
			robot.interact(() -> root.setContainerCollapsed(tools, false));
			WaitForAsyncUtils.waitForFxEvents();
			robot.interact(() -> root.setContainerSizePx(tools, 120));
			WaitForAsyncUtils.waitForFxEvents();

			// Collapse the leaf again.
			// The recent size should be remembered, not the size from before the first uncollapse.
			robot.interact(() -> root.setContainerCollapsed(tools, true));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(tools.getUncollapsedSize()).isCloseTo(120, offset(3.0));
		}

		@Test
		void rejectsInvalidSizes() {
			DockContainerLeaf leaf = new Bento().dockBuilding().leaf("leaf-invalid-size");
			for (double size : new double[]{0, -1, Double.POSITIVE_INFINITY})
				assertThatThrownBy(() -> leaf.setUncollapsedSize(size)).isInstanceOf(IllegalArgumentException.class);

			leaf.setUncollapsedSize(10);
			assertThat(leaf.getUncollapsedSize()).isEqualTo(10);
			leaf.setUncollapsedSize(Double.NaN);
			assertThat(leaf.getUncollapsedSize()).isNaN();
		}

		private void build() {
			DockBuilding builder = new Bento().dockBuilding();
			root = builder.root("root");
			root.setOrientation(Orientation.VERTICAL);
			main = builder.leaf("main");
			tools = builder.leaf("tools");
			tools.setSide(Side.BOTTOM);
			root.addContainers(main, tools);
			for (DockContainerLeaf leaf : new DockContainerLeaf[]{main, tools}) {
				Dockable dockable = builder.dockable(leaf.getIdentifier() + "-dockable");
				dockable.setNode(new Label(leaf.getIdentifier()));
				leaf.addDockable(dockable);
			}
		}

		private void show(FxRobot robot) {
			robot.interact(() -> {
				stage = new Stage();
				stage.setScene(new Scene(root, WINDOW_SIZE, WINDOW_SIZE));
				stage.show();
			});
			WaitForAsyncUtils.waitForFxEvents();
			WaitForAsyncUtils.waitForFxEvents();
		}
	}

	/**
	 * Adding a dockable that is in another leaf moves it.
	 * <p>
	 * Layout used:
	 * <pre>
	 * root
	 *  +- inner
	 *  |   +- leafA (a1)
	 *  |   +- leafB (b1)
	 *  |   \- leafD (d1)
	 *  \- leafC (c1)
	 * </pre>
	 */
	@Nested
	class MovingDockables {
		private Bento bento;
		private DockBuilding builder;
		private DockContainerRootBranch root;
		private DockContainerBranch inner;
		private DockContainerLeaf leafA, leafB, leafC, leafD;
		private Dockable a1, b1, c1, d1;

		@Test
		void addingADockableMovesItFromItsContainer(FxRobot robot) {
			robot.interact(() -> {
				build();
				assertThat(leafC.addDockable(a1)).isTrue();

				assertThat(a1.getContainer()).isSameAs(leafC);
				assertThat(leafC.getDockables()).containsExactly(c1, a1);
				assertThat(leafA.getDockables()).isEmpty();

				// Leaf A was left empty, and so is pruned.
				assertThat(inner.getChildContainers()).containsExactly(leafB, leafD);
			});
		}

		@Test
		void movedDockableIsReportedAsRemovedThenAdded(FxRobot robot) {
			robot.interact(() -> {
				build();
				List<DockEvent> events = new ArrayList<>();
				bento.events().addEventListener(event -> {
					if (event instanceof DockEvent.DockableAdded || event instanceof DockEvent.DockableRemoved)
						events.add(event);
				});

				leafC.addDockable(0, a1);

				assertThat(events).containsExactly(
						new DockEvent.DockableRemoved(a1, leafA),
						new DockEvent.DockableAdded(leafC, a1));
				assertThat(leafC.getDockables()).containsExactly(a1, c1);
			});
		}

		@Test
		void dockableIsNotMovedIfItCannotBeAdded(FxRobot robot) {
			robot.interact(() -> {
				build();
				assertThat(leafC.addDockable(99, a1)).isFalse();
				assertThat(leafA.addDockable(a1)).isFalse();

				assertThat(a1.getContainer()).isSameAs(leafA);
				assertThat(leafA.getDockables()).containsExactly(a1);
				assertThat(leafC.getDockables()).containsExactly(c1);
			});
		}

		private void build() {
			bento = new Bento();
			builder = bento.dockBuilding();
			root = builder.root("root");
			inner = builder.branch("inner");
			leafA = builder.leaf("leafA");
			leafB = builder.leaf("leafB");
			leafC = builder.leaf("leafC");
			leafD = builder.leaf("leafD");
			root.addContainers(inner, leafC);
			inner.addContainers(leafA, leafB, leafD);
			a1 = builder.dockable("a1");
			b1 = builder.dockable("b1");
			c1 = builder.dockable("c1");
			d1 = builder.dockable("d1");
			leafA.addDockable(a1);
			leafB.addDockable(b1);
			leafC.addDockable(c1);
			leafD.addDockable(d1);
		}
	}

	/**
	 * Closing a dockable runs its close listeners and fires {@link DockEvent.DockableClosing}.
	 * A forced close does so too, but cannot be refused.
	 */
	@Nested
	class Closing {
		private Bento bento;
		private DockContainerLeaf leaf;
		private Dockable dockable;
		private List<String> log;

		@Test
		void closingRemovesTheDockableAfterNotifying(FxRobot robot) {
			robot.interact(() -> {
				build(true);

				assertThat(leaf.closeDockable(dockable)).isTrue();

				assertThat(leaf.getDockables()).isEmpty();
				assertThat(log).containsExactly("listener", "closing", "removed");
			});
		}

		@Test
		void closingRefusesADockableThatIsNotClosable(FxRobot robot) {
			robot.interact(() -> {
				build(false);

				assertThat(leaf.closeDockable(dockable)).isFalse();

				assertThat(leaf.getDockables()).containsExactly(dockable);
				assertThat(log).isEmpty();
			});
		}

		@Test
		void closingCanBeCancelled(FxRobot robot) {
			robot.interact(() -> {
				build(true);
				cancelClosing();

				assertThat(leaf.closeDockable(dockable)).isFalse();

				assertThat(leaf.getDockables()).containsExactly(dockable);
				assertThat(log).containsExactly("listener", "closing");
			});
		}

		@Test
		void forceClosingRemovesADockableThatIsNotClosable(FxRobot robot) {
			robot.interact(() -> {
				build(false);

				assertThat(leaf.forceCloseDockable(dockable)).isTrue();

				assertThat(leaf.getDockables()).isEmpty();
				assertThat(log).containsExactly("listener", "closing", "removed");
			});
		}

		@Test
		void forceClosingIgnoresCancellation(FxRobot robot) {
			robot.interact(() -> {
				build(true);
				cancelClosing();

				assertThat(leaf.forceCloseDockable(dockable)).isTrue();

				assertThat(leaf.getDockables()).isEmpty();
				assertThat(log).containsExactly("listener", "closing", "removed");
			});
		}

		@Test
		void forceClosingADockableOfAnotherContainerDoesNothing(FxRobot robot) {
			robot.interact(() -> {
				build(true);
				DockContainerLeaf other = bento.dockBuilding().leaf("other");

				assertThat(other.forceCloseDockable(dockable)).isFalse();

				assertThat(leaf.getDockables()).containsExactly(dockable);
				assertThat(log).isEmpty();
			});
		}

		private void cancelClosing() {
			bento.events().addEventListener(event -> {
				if (event instanceof DockEvent.DockableClosing closing)
					closing.cancel();
			});
		}

		private void build(boolean closable) {
			bento = new Bento();
			log = new ArrayList<>();
			leaf = bento.dockBuilding().leaf("leaf");
			dockable = bento.dockBuilding().dockable("dockable");
			dockable.setClosable(closable);
			dockable.addCloseListener((path, closed) -> log.add("listener"));
			leaf.addDockable(dockable);
			bento.events().addEventListener(event -> {
				if (event instanceof DockEvent.DockableClosing)
					log.add("closing");
				else if (event instanceof DockEvent.DockableRemoved)
					log.add("removed");
			});
		}
	}
}
