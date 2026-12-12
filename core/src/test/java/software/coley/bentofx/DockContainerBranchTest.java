package software.coley.bentofx;

import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.geometry.Side;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.event.DockEvent;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

/**
 * Tests for {@link DockContainerBranch}.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class DockContainerBranchTest {
	@Test
	void indexedInsertionKeepsModelAndVisualOrderAligned() throws Exception {
		onFxThread(() -> {
			var building = new Bento().dockBuilding();
			var root = building.root("root");
			var center = building.branch("center");
			var first = building.branch("first");
			var middle = building.branch("middle");
			var last = building.branch("last");
			root.addContainer(center);
			root.addContainer(0, first);
			root.addContainer(1, middle);
			root.addContainer(last);

			assertThat(root.getChildContainers()).containsExactly(first, middle, center, last);
			assertAligned(root);
			assertThat(middle.getParentContainer()).isSameAs(root);
		});
	}

	@Test
	void pruningAnInsertedBranchPreservesItsSibling() throws Exception {
		onFxThread(() -> {
			var building = new Bento().dockBuilding();
			var root = building.root("root");
			var center = building.branch("center");
			var sidebar = building.branch("sidebar");
			root.addContainer(center);
			root.addContainer(0, sidebar);
			var retained = building.leaf("retained");
			var removed = building.leaf("removed");
			sidebar.addContainers(retained, removed);
			assertThat(sidebar.removeContainer(removed)).isTrue();

			assertThat(root.getChildContainers()).containsExactly(retained, center);
			assertAligned(root);
			assertThat(retained.getParentContainer()).isSameAs(root);
			assertThat(center.getParentContainer()).isSameAs(root);
			assertThat(sidebar.getParentContainer()).isNull();
		});
	}

	@Test
	void removingDockablesThroughAnAncestorPrunesEmptiedLeaves() throws Exception {
		onFxThread(() -> {
			var building = new Bento().dockBuilding();
			var root = building.root("root");
			var inner = building.branch("inner");
			var leafA = building.leaf("leafA");
			var leafB = building.leaf("leafB");
			var leafC = building.leaf("leafC");
			root.addContainers(inner, leafC);
			inner.addContainers(leafA, leafB);
			var a1 = building.dockable("a1");
			var b1 = building.dockable("b1");
			leafA.addDockable(a1);
			leafB.addDockable(b1);
			leafC.addDockable(building.dockable("c1"));

			assertThat(root.removeDockable(b1)).isTrue();
			assertThat(root.getChildContainers()).containsExactly(leafA, leafC);

			assertThat(root.closeDockable(a1)).isTrue();
			assertThat(root.getChildContainers()).containsExactly(leafC);
		});
	}

	@Test
	void forceClosingThroughAnAncestorIgnoresClosableAndPrunes() throws Exception {
		onFxThread(() -> {
			var building = new Bento().dockBuilding();
			var root = building.root("root");
			var leafA = building.leaf("leafA");
			var leafB = building.leaf("leafB");
			root.addContainers(leafA, leafB);
			var a1 = building.dockable("a1");
			a1.setClosable(false);
			leafA.addDockable(a1);
			leafB.addDockable(building.dockable("b1"));

			assertThat(root.closeDockable(a1)).isFalse();
			assertThat(root.getChildContainers()).containsExactly(leafA, leafB);

			assertThat(root.forceCloseDockable(a1)).isTrue();
			assertThat(root.getChildContainers()).containsExactly(leafB);
		});
	}

	/**
	 * Reading and setting the sizes of child containers.
	 */
	@Nested
	class Sizing {
		private static final double TOLERANCE = 2.5;
		private DockContainerRootBranch root;
		private DockContainerLeaf left;
		private DockContainerLeaf middle;
		private DockContainerLeaf right;
		private Stage stage;

		@AfterEach
		void closeStage() throws Exception {
			if (stage != null)
				onFxThread(stage::close);
		}

		@Test
		void sizeIsNotKnownBeforeLayoutOrForUnknownContainers() throws Exception {
			onFxThread(this::build);
			assertThat(root.getContainerSizePx(middle)).isNaN();
			assertThat(root.getContainerSizePercent(middle)).isNaN();

			show(800);
			assertThat(root.getContainerSizePx(middle)).isGreaterThan(0);
			onFxThread(() -> {
				DockContainerLeaf stranger = new Bento().dockBuilding().leaf("stranger");
				assertThat(root.getContainerSizePx(stranger)).isNaN();
				assertThat(root.getContainerSizePercent(stranger)).isNaN();
			});
		}

		@Test
		void middleChildCanBeSized() throws Exception {
			onFxThread(this::build);
			show(800);
			double leftBefore = root.getContainerSizePx(left);

			onFxThread(() -> assertThat(root.setContainerSizePx(middle, 250)).isTrue());
			WaitForAsyncUtils.waitForFxEvents();

			assertThat(root.getContainerSizePx(middle)).isCloseTo(250, offset(TOLERANCE));
			assertThat(root.getContainerSizePx(left)).isCloseTo(leftBefore, offset(TOLERANCE));

			// The remainder is taken up by the two dividers.
			assertThat(sizeSum()).isBetween(780.0, 800.0);
		}

		@Test
		void firstAndLastChildCanBeSizedExactly() throws Exception {
			onFxThread(this::build);
			show(800);

			onFxThread(() -> {
				root.setContainerSizePx(left, 150);
				root.setContainerSizePx(right, 120);
			});
			WaitForAsyncUtils.waitForFxEvents();

			assertThat(root.getContainerSizePx(left)).isCloseTo(150, offset(TOLERANCE));
			assertThat(root.getContainerSizePx(right)).isCloseTo(120, offset(TOLERANCE));
		}

		@Test
		void percentSizesRoundTripForEveryChild() throws Exception {
			onFxThread(this::build);
			show(800);

			for (DockContainerLeaf leaf : new DockContainerLeaf[]{left, middle, right}) {
				onFxThread(() -> assertThat(root.setContainerSizePercent(leaf, 0.25))
						.describedAs("applied %s", leaf.getIdentifier()).isTrue());
				WaitForAsyncUtils.waitForFxEvents();
				assertThat(root.getContainerSizePercent(leaf))
						.describedAs("percent of %s", leaf.getIdentifier())
						.isCloseTo(0.25, offset(TOLERANCE / 800));
			}
		}

		@Test
		void nestedContainersAreSizedWithinTheirOwnBranch() throws Exception {
			DockContainerLeaf[] nested = new DockContainerLeaf[2];
			onFxThread(() -> {
				build();
				DockBuilding builder = middle.getBento().dockBuilding();
				DockContainerBranch inner = builder.branch("inner");
				inner.setOrientation(Orientation.VERTICAL);
				nested[0] = builder.leaf("inner-top");
				nested[1] = builder.leaf("inner-bottom");
				inner.addContainers(nested[0], nested[1]);
				addDockable(builder, nested[0]);
				addDockable(builder, nested[1]);
				root.replaceContainer(middle, inner);
			});
			show(800);

			onFxThread(() -> root.setContainerSizePx(nested[0], 100));
			WaitForAsyncUtils.waitForFxEvents();

			assertThat(root.getContainerSizePx(nested[0])).isCloseTo(100, offset(TOLERANCE));
			assertThat(root.getContainerSizePercent(nested[0])).isCloseTo(100.0 / 400, offset(0.01));
		}

		@Test
		void requestsBeforeDisplayAreAppliedOnceLaidOut() throws Exception {
			onFxThread(() -> {
				build();
				root.setContainerSizePx(left, 100);
				root.setContainerSizePx(middle, 250);
			});
			show(800);
			assertThat(root.getContainerSizePx(left)).isCloseTo(100, offset(TOLERANCE));
			assertThat(root.getContainerSizePx(middle)).isCloseTo(250, offset(TOLERANCE));
		}

		@Test
		void requestsOnceSceneExistsButBeforeDisplayAreAppliedOnceLaidOut() throws Exception {
			onFxThread(() -> {
				build();
				stage = new Stage();
				stage.setScene(new Scene(root, 800, 400));
				root.setContainerSizePx(left, 100);
				root.setContainerSizePx(middle, 250);
				stage.show();
			});
			WaitForAsyncUtils.waitForFxEvents();
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(root.getContainerSizePx(left)).isCloseTo(100, offset(TOLERANCE));
			assertThat(root.getContainerSizePx(middle)).isCloseTo(250, offset(TOLERANCE));
		}

		@Test
		void fixedSizeChildKeepsItsSizeInAWindowOfADifferentSize() throws Exception {
			onFxThread(this::build);
			show(800);
			onFxThread(() -> root.setContainerSizePx(left, 200));
			WaitForAsyncUtils.waitForFxEvents();
			double[] savedPositions = root.getDividerPositions();
			double savedLeft = root.getContainerSizePx(left);
			onFxThread(stage::close);

			// Recreate in a wider window: divider positions, then the size of the child that does not scale.
			onFxThread(() -> {
				build();
				DockContainerBranch.setResizableWithParent(left, false);
				root.setDividerPositions(savedPositions);
				root.setContainerSizePx(left, savedLeft);
			});
			show(1200);

			assertThat(root.getContainerSizePx(left)).isCloseTo(savedLeft, offset(TOLERANCE));
		}

		@Test
		void percentOfCollapsedContainerIsRememberedForExpansion() throws Exception {
			onFxThread(this::build);
			show(800);
			onFxThread(() -> root.setContainerCollapsed(right, true));
			WaitForAsyncUtils.waitForFxEvents();
			double collapsed = root.getContainerSizePx(right);

			onFxThread(() -> root.setContainerSizePercent(right, 0.25));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(root.getContainerSizePx(right)).isCloseTo(collapsed, offset(1.0));

			onFxThread(() -> root.setContainerCollapsed(right, false));
			WaitForAsyncUtils.waitForFxEvents();
			assertThat(root.getContainerSizePx(right)).isCloseTo(200, offset(TOLERANCE));
		}

		private double sizeSum() {
			return root.getContainerSizePx(left) + root.getContainerSizePx(middle) + root.getContainerSizePx(right);
		}

		private void build() {
			DockBuilding builder = new Bento().dockBuilding();
			root = builder.root("root");
			root.setOrientation(Orientation.HORIZONTAL);
			left = builder.leaf("left");
			middle = builder.leaf("middle");
			right = builder.leaf("right");
			right.setSide(Side.RIGHT);
			root.addContainers(left, middle, right);
			for (DockContainerLeaf leaf : new DockContainerLeaf[]{left, middle, right})
				addDockable(builder, leaf);
		}

		private static void addDockable(DockBuilding builder, DockContainerLeaf leaf) {
			Dockable dockable = builder.dockable(leaf.getIdentifier() + "-dockable");
			dockable.setNode(new Label(leaf.getIdentifier()));
			leaf.addDockable(dockable);
		}

		private void show(double width) throws Exception {
			onFxThread(() -> {
				stage = new Stage();
				stage.setScene(new Scene(root, width, 400));
				stage.show();
			});
			WaitForAsyncUtils.waitForFxEvents();
			WaitForAsyncUtils.waitForFxEvents();
		}
	}

	/**
	 * Adding or replacing with a container that is in another branch moves it.
	 * <p>
	 * Layout used:
	 * <pre>
	 * root
	 *  +- inner
	 *  |   +- leafA
	 *  |   +- leafB
	 *  |   \- leafD
	 *  \- leafC
	 * </pre>
	 */
	@Nested
	class Reparenting {
		@Test
		void addingAContainerMovesItFromItsParent() throws Exception {
			onFxThread(() -> {
				build();
				assertThat(root.addContainer(0, leafA)).isTrue();

				assertThat(leafA.getParentContainer()).isSameAs(root);
				assertThat(root.getChildContainers()).containsExactly(leafA, inner, leafC);
				assertThat(inner.getChildContainers()).containsExactly(leafB, leafD);
				assertAligned(root);
				assertAligned(inner);
			});
		}

		@Test
		void parentLeftWithOneChildIsSimplifiedAfterTheMove() throws Exception {
			onFxThread(() -> {
				build();
				inner.removeContainer(leafD);
				// Inner is now (A, B)
				root.addContainer(0, leafA);

				assertThat(root.getChildContainers()).containsExactly(leafA, leafB, leafC);
				assertThat(leafB.getParentContainer()).isSameAs(root);
				assertAligned(root);
			});
		}

		@Test
		void moveCanBeDeferredLikeAnyOtherPruning() throws Exception {
			onFxThread(() -> {
				build();
				inner.removeContainer(leafD);
				bento.suspendPruning(() -> {
					root.addContainer(0, leafA);
					assertThat(root.getChildContainers()).containsExactly(leafA, inner, leafC);
					assertThat(inner.getChildContainers()).containsExactly(leafB);
					inner.addContainer(leafD);
				});

				// The old parent got another child so it is kept.
				assertThat(root.getChildContainers()).containsExactly(leafA, inner, leafC);
				assertThat(inner.getChildContainers()).containsExactly(leafB, leafD);
			});
		}

		@Test
		void containerIsNotMovedIfItCannotBeAdded() throws Exception {
			onFxThread(() -> {
				build();
				assertThat(root.addContainer(99, leafA)).isFalse();
				assertThat(inner.addContainer(leafA)).isFalse();

				assertThat(leafA.getParentContainer()).isSameAs(inner);
				assertThat(inner.getChildContainers()).containsExactly(leafA, leafB, leafD);
				assertAligned(inner);
			});
		}

		@Test
		void containerCannotBeAddedToItselfOrWithinItself() throws Exception {
			onFxThread(() -> {
				build();
				assertThatThrownBy(() -> inner.addContainer(inner)).isInstanceOf(IllegalArgumentException.class);
				assertThatThrownBy(() -> inner.addContainer(root)).isInstanceOf(IllegalArgumentException.class);
				assertThatThrownBy(() -> inner.replaceContainer(leafA, root)).isInstanceOf(IllegalArgumentException.class);
				assertThatThrownBy(() -> root.replaceContainer(leafC, root)).isInstanceOf(IllegalArgumentException.class);

				assertThat(root.getChildContainers()).containsExactly(inner, leafC);
				assertThat(inner.getChildContainers()).containsExactly(leafA, leafB, leafD);
				assertThat(root.getParentContainer()).isNull();
				assertAligned(root);
				assertAligned(inner);
			});
		}

		@Test
		void replacementIsMovedFromItsParent() throws Exception {
			onFxThread(() -> {
				build();
				assertThat(root.replaceContainer(leafC, leafA)).isTrue();

				assertThat(leafC.getParentContainer()).isNull();
				assertThat(leafA.getParentContainer()).isSameAs(root);
				assertThat(root.getChildContainers()).containsExactly(inner, leafA);
				assertThat(inner.getChildContainers()).containsExactly(leafB, leafD);
				assertAligned(root);
				assertAligned(inner);
			});
		}

		@Test
		void replacementThatIsAlreadyAChildIsRefused() throws Exception {
			onFxThread(() -> {
				build();
				assertThat(inner.replaceContainer(leafA, leafB)).isFalse();
				assertThat(inner.getChildContainers()).containsExactly(leafA, leafB, leafD);
				assertAligned(inner);
			});
		}

		@Test
		void prunedBranchDoesNotKeepItsChild() throws Exception {
			onFxThread(() -> {
				build();
				inner.removeContainer(leafA);
				inner.removeContainer(leafB);

				assertThat(root.getChildContainers()).containsExactly(leafD, leafC);
				assertThat(inner.getChildContainers()).isEmpty();
				assertThat(inner.getItems()).isEmpty();
				assertThat(inner.getParentContainer()).isNull();
				assertAligned(root);
			});
		}

		@Test
		void removingAContainerReportsItHavingNoParent() throws Exception {
			onFxThread(() -> {
				build();
				List<DockEvent.ContainerParentChanged> events = new ArrayList<>();
				bento.events().addEventListener(event -> {
					if (event instanceof DockEvent.ContainerParentChanged changed)
						events.add(changed);
				});

				inner.removeContainer(leafA);
				root.removeContainer(inner);

				assertThat(events).containsExactly(
						new DockEvent.ContainerParentChanged(leafA, inner, null),
						new DockEvent.ContainerParentChanged(inner, root, null));
			});
		}

		private Bento bento;
		private DockContainerRootBranch root;
		private DockContainerBranch inner;
		private DockContainerLeaf leafA, leafB, leafC, leafD;

		private void build() {
			bento = new Bento();
			DockBuilding builder = bento.dockBuilding();
			root = builder.root("root");
			inner = builder.branch("inner");
			leafA = builder.leaf("leafA");
			leafB = builder.leaf("leafB");
			leafC = builder.leaf("leafC");
			leafD = builder.leaf("leafD");
			root.addContainers(inner, leafC);
			inner.addContainers(leafA, leafB, leafD);
		}
	}

	private static void assertAligned(@NonNull DockContainerBranch branch) {
		assertThat(branch.getItems()).containsExactlyElementsOf(
				branch.getChildContainers().stream().map(DockContainer::asRegion).toList());
		for (DockContainer child : branch.getChildContainers())
			assertThat(child.getParentContainer()).isSameAs(branch);
	}

	private static void onFxThread(@NonNull Runnable action) throws Exception {
		FutureTask<Void> task = new FutureTask<>(action, null);
		Platform.runLater(task);
		try {
			task.get(10, TimeUnit.SECONDS);
		} catch (ExecutionException e) {
			if (e.getCause() instanceof Error error)
				throw error;
			throw e;
		}
	}
}
