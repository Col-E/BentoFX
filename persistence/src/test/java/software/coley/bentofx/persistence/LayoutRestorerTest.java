package software.coley.bentofx.persistence;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import software.coley.bentofx.Bento;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.FormatVersion;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.model.RootData;
import software.coley.bentofx.persistence.util.TestLayoutUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link LayoutRestorer}.
 * Layouts are written as text, see {@link TestLayoutUtil}.
 *
 * @see LayoutRestorerStateTest
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class LayoutRestorerTest {
	private static final PersistenceHooks NO_HOOKS = new PersistenceHooks() {};
	private Bento bento;

	@Test
	void liveContainersAreReusedAndPutInTheSavedOrder(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1],b[b1],c[c1])").getFirst();
			DockContainer a = container("a"), b = container("b"), c = container("c");

			LoadResult result = restore("root(c[c1],a[a1],b[b1])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(c[c1],a[a1],b[b1])");
			assertThat(root.getChildContainers()).containsExactly(c, a, b);
			assertThat(result.created()).isEmpty();
			assertThat(result.reused()).containsExactly("c1", "a1", "b1");
			assertThat(result.warnings()).isEmpty();
		});
	}

	@Test
	void aLayoutThatIsAlreadyRightIsLeftAlone(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1,a2],b(c[c1],d[d1]))").getFirst();
			List<String> events = new ArrayList<>();
			bento.events().addEventListener(event -> events.add(event.getClass().getSimpleName()));

			restore("root(a[a1,a2],b(c[c1],d[d1]))");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[a1,a2],b(c[c1],d[d1]))");
			assertThat(events).as("nothing but the bracket").containsExactly("LayoutRestoring", "LayoutRestored");
		});
	}

	@Test
	void aContainerThatIsNotLiveIsMadeByTheDockBuilding(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1])").getFirst();
			bento.dockBuilding().setLeafInitializer(leaf -> leaf.setCanSplit(false));
			bento.dockBuilding().setBranchInitializer(branch -> branch.setPruneWhenEmpty(false));

			LoadResult result = restore("root(a[a1],n(m[x],o[y]))");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[a1],n(m[x],o[y]))");
			assertThat(result.created()).containsExactly("n", "m", "o");
			assertThat(((DockContainerBranch) container("n")).doPruneWhenEmpty()).as("branch initializer").isFalse();
			assertThat(((DockContainerLeaf) container("m")).canSplitProperty().get()).as("leaf initializer").isFalse();
			assertThat(((DockContainerLeaf) container("a")).canSplitProperty().get()).as("not run on one that was live").isTrue();
		});
	}

	@Test
	void aLiveContainerIsMovedToAnotherParent(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(X(a[a1],b[b1]),c[c1])").getFirst();
			DockContainer a = container("a"), x = container("X");

			restore("root(a[a1],X(b[b1],d[d1]),c[c1])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[a1],X(b[b1],d[d1]),c[c1])");
			assertThat(container("a")).isSameAs(a);
			assertThat(a.getParentContainer()).isSameAs(root);
			assertThat(container("X")).isSameAs(x);
			assertThat(((DockContainerBranch) x).getChildContainers()).doesNotContain(a);
		});
	}

	@Test
	void containersCanSwapPlacesWithTheirDescendants(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(X(Y(a[a1],b[b1]),c[c1]),d[d1])").getFirst();
			DockContainer x = container("X"), y = container("Y"), a = container("a");

			restore("root(Y(X(a[a1],c[c1]),b[b1]),d[d1])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(Y(X(a[a1],c[c1]),b[b1]),d[d1])");
			assertThat(container("X")).isSameAs(x);
			assertThat(container("Y")).isSameAs(y);
			assertThat(container("a")).isSameAs(a);
		});
	}

	@Test
	void newContainersCanHoldLiveOnes(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1,a2],b[b1])").getFirst();
			DockContainer b = container("b");
			Dockable a2 = dockable("a2");

			LoadResult result = restore("root(n(b[b1],m[a2]),a[a1])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(n(b[b1],m[a2]),a[a1])");
			assertThat(container("b")).isSameAs(b);
			assertThat(dockable("a2")).isSameAs(a2);
			assertThat(result.created()).containsExactly("n", "m");
		});
	}

	@Test
	void aDockableIsMovedBetweenLeaves(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1,a2],b[b1])").getFirst();
			Dockable a1 = dockable("a1"), a2 = dockable("a2"), b1 = dockable("b1");

			LoadResult result = restore("root(a[a2],b[b1,a1])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[a2],b[b1,a1])");
			assertThat(dockable("a1")).isSameAs(a1);
			assertThat(a1.getContainer()).isSameAs(container("b"));
			assertThat(a2.getContainer()).isSameAs(container("a"));
			assertThat(b1.getContainer()).isSameAs(container("b"));
			assertThat(result.reused()).containsExactly("a2", "b1", "a1");
			assertThat(result.bare()).isEmpty();
		});
	}

	@Test
	void dockablesInALeafAreReordered(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[x,y,z])").getFirst();
			Dockable x = dockable("x"), y = dockable("y"), z = dockable("z");

			restore("root(a[z,x,y])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[z,x,y])");
			assertThat(((DockContainerLeaf) container("a")).getDockables()).containsExactly(z, x, y);
		});
	}

	@Test
	void aDockableThatIsNotLiveIsSuppliedByTheHook(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1])").getFirst();
			List<String> asked = new ArrayList<>();
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public Dockable resolveDockable(String id, DockableData data) {
					asked.add(id + ":" + data.id());
					Dockable dockable = bento.dockBuilding().dockable(id);
					dockable.setNode(new Label("supplied"));
					return dockable;
				}
			};

			LoadResult result = restore("root(a[a1,gone])", hooks);

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[a1,gone])");
			assertThat(asked).as("only for what is not live").containsExactly("gone:gone");
			assertThat(result.resolved()).containsExactly("gone");
			assertThat(result.bare()).isEmpty();
			assertThat(PersistenceKeys.isBare(dockable("gone"))).isFalse();
			assertThat(dockable("gone").getNode()).isInstanceOf(Label.class);
		});
	}

	@Test
	void aHookThatSuppliesTheWrongDockableIsAnError(FxRobot robot) {
		robot.interact(() -> {
			live("root(a[a1])");
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public Dockable resolveDockable(String id, DockableData data) {
					return bento.dockBuilding().dockable("something-else");
				}
			};

			assertThatThrownBy(() -> LayoutRestorer.restore(bento, TestLayoutUtil.snapshot("root(a[a1,gone])"), hooks))
					.isInstanceOf(LayoutPersistenceException.class)
					.hasMessageContainingAll("'gone'", "'something-else'");
		});
	}

	@Test
	void aHookThatThrowsIsReportedWithTheDockable(FxRobot robot) {
		robot.interact(() -> {
			live("root(a[a1])");
			IllegalStateException failure = new IllegalStateException("boom");
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public Dockable resolveDockable(String id, DockableData data) {
					throw failure;
				}
			};

			assertThatThrownBy(() -> LayoutRestorer.restore(bento, TestLayoutUtil.snapshot("root(a[a1,gone])"), hooks))
					.isInstanceOf(LayoutPersistenceException.class)
					.hasMessageContainingAll("'gone'", "boom").hasCause(failure);
		});
	}

	@Test
	void aDockableNobodySuppliesIsMadeBare(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1])").getFirst();

			LoadResult result = restore("root(a[a1,gone])");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(a[a1,gone])");
			assertThat(result.bare()).containsExactly("gone");
			assertThat(result.resolved()).isEmpty();
			Dockable gone = dockable("gone");
			assertThat(PersistenceKeys.isBare(gone)).isTrue();
			assertThat(PersistenceKeys.isBare(dockable("a1"))).isFalse();
			Node node = gone.getNode();
			assertThat(node.getStyleClass()).contains("bare-dockable");
			assertThat(((Label) node).getText()).contains("could not be restored").contains("gone");
			assertThat(gone.getTitle()).as("the id, as the snapshot has no title").isEqualTo("gone");
		});
	}

	@Test
	void aBareDockableHasTheSavedTitle(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1])").getFirst();
			DockableData titled = new DockableData("gone", "Saved Title", null, null, null, null, Attributes.empty());
			LeafData leaf = new LeafData("a", null, null, null, null, null, List.of(titled), null, null, null, Attributes.empty());
			BranchData branch = new BranchData("root", null, null, List.of(leaf), null, null, null, Attributes.empty());
			LayoutSnapshot snapshot = new LayoutSnapshot(FormatVersion.CURRENT, List.of(new RootData(branch, null)));

			try {
				LayoutRestorer.restore(bento, snapshot, NO_HOOKS);
			} catch (LayoutPersistenceException e) {
				throw new AssertionError(e);
			}

			assertThat(dockable("gone").getTitle()).isEqualTo("Saved Title");
		});
	}

	@Test
	void aBareDockableIsNotMadeByThePlaceholderFactory(FxRobot robot) {
		robot.interact(() -> {
			live("root(a[a1])");
			bento.placeholderBuilding().setDockablePlaceholderFactory(dockable -> {
				throw new AssertionError("The placeholder factory is for dockables that have nothing in them");
			});

			restore("root(a[a1,gone])");

			assertThat(dockable("gone").getNode()).isInstanceOf(Label.class);
		});
	}

	@Test
	void aContainerOfAnotherKindIsNotReused(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(x(n[a1],m[m1]),b[b1])").getFirst();
			DockContainer oldX = container("x");

			LoadResult result = restore("root(x[a1],b[b1])");

			assertThat(root.getChildContainers().getFirst()).as("a new leaf").isNotSameAs(oldX).isInstanceOf(DockContainerLeaf.class);
			assertThat(((DockContainerLeaf) root.getChildContainers().getFirst()).getDockables()).extracting(Dockable::getIdentifier).containsExactly("a1");
			assertThat(result.created()).containsExactly("x");
			assertThat(result.warnings()).singleElement().asString().contains("'x'", "a branch", "a leaf");
		});
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(x[a1],b[b1])").getFirst();
			DockContainer oldX = container("x");

			LoadResult result = restore("root(x(n[a1],m[m1]),b[b1])");

			assertThat(root.getChildContainers().getFirst()).as("a new branch").isNotSameAs(oldX).isInstanceOf(DockContainerBranch.class);
			assertThat(TestLayoutUtil.shape(root.getChildContainers().getFirst())).isEqualTo("x(n[a1],m[m1])");
			assertThat(result.created()).containsExactly("x", "n", "m");
			assertThat(result.warnings()).singleElement().asString().contains("'x'", "a leaf", "a branch");
		});
	}

	@Test
	void aRootCannotBeMovedIntoAnotherContainer(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1]);other(c[c1])").getFirst();

			LoadResult result = restore("root(other[a1])");

			DockContainerRootBranch other = (DockContainerRootBranch) container("other");
			assertThat(other.getParentContainer()).isNull();
			assertThat(root.getChildContainers().getFirst()).isNotSameAs(other);
			assertThat(result.created()).containsExactly("other");
			assertThat(result.warnings()).singleElement().asString().contains("'other'", "a root", "a leaf");
		});
	}

	@Test
	void aRootIsNotReusedAsABranch(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1]);other(c[c1],d[d1])").getFirst();
			DockContainerRootBranch other = (DockContainerRootBranch) container("other");

			LoadResult result = restore("root(other(c[c1],d[d1]),a[a1])");

			assertThat(other.getParentContainer()).isNull();
			assertThat(root.getChildContainers().getFirst()).isNotSameAs(other).isInstanceOf(DockContainerBranch.class);
			assertThat(TestLayoutUtil.shape(root)).isEqualTo("root(other(c[c1],d[d1]),a[a1])");
			assertThat(result.created()).containsExactly("other");
			assertThat(result.warnings()).singleElement().asString().contains("'other'", "a root", "a branch");
		});
	}

	@Test
	void aSavedDockableWhoseIdentifierIsAContainerGetsAWarning(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1])").getFirst();

			LoadResult result = restore("root(b[a])");

			assertThat(result.bare()).containsExactly("a");
			assertThat(result.warnings()).singleElement().asString().contains("'a'", "a leaf", "a dockable");
			assertThat(((DockContainerLeaf) container("b")).getDockables()).extracting(Dockable::getIdentifier).containsExactly("a");
		});
	}

	@Test
	void aLiveLayoutThatUsesAnIdentifierTwiceIsRefusedBeforeAnythingChanges(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			DockContainerRootBranch root = bento.dockBuilding().root("root");
			for (String id : List.of("a", "b", "a")) {
				DockContainerLeaf leaf = bento.dockBuilding().leaf(id);
				leaf.addDockable(bento.dockBuilding().dockable(id + "-dockable-" + root.getChildContainers().size()));
				root.addContainer(leaf);
			}
			new Scene(root, 800, 600);
			String before = TestLayoutUtil.shape(root);
			List<String> events = new ArrayList<>();
			bento.events().addEventListener(event -> events.add(event.toString()));

			assertThatThrownBy(() -> LayoutRestorer.restore(bento, TestLayoutUtil.snapshot("root(b[b1],a[a1])"), NO_HOOKS))
					.isInstanceOf(LayoutPersistenceException.class)
					.hasMessageContainingAll("restored", "'a'");

			assertThat(TestLayoutUtil.shape(root)).isEqualTo(before);
			assertThat(events).isEmpty();
		});
	}

	@Test
	void nothingIsPrunedWhileTheLayoutIsBeingChanged(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(L[a1],M[m1])").getFirst();
			DockContainer l = container("L");
			AtomicBoolean checked = new AtomicBoolean();
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public Dockable resolveDockable(String id, DockableData data) {
					// This is asked for part way through. a1 has been taken from L, which is empty, and would be pruned.
					assertThat(((DockContainerLeaf) l).getDockables()).isEmpty();
					assertThat(l.getParentContainer()).as("L is not pruned yet").isSameAs(root);
					checked.set(true);
					return null;
				}
			};

			restore("root(M[m1,a1,x],L[])", hooks);

			assertThat(checked).isTrue();
			assertThat(TestLayoutUtil.shape(container("M"))).isEqualTo("M[m1,a1,x]");
		});
	}

	@Test
	void aRootThatIsNotLiveIsSkippedWithAWarning(FxRobot robot) {
		robot.interact(() -> {
			DockContainerRootBranch root = live("root(a[a1])").getFirst();

			LoadResult result = restore("root(a[a1]);elsewhere(b[b1])");

			assertThat(TestLayoutUtil.shape(bento)).isEqualTo("root(a[a1])");
			assertThat(root.getChildContainers()).hasSize(1);
			assertThat(result.warnings()).singleElement().asString().contains("'elsewhere'");
			assertThat(result.created()).isEmpty();
		});
	}

	@Test
	void theLayoutMustBeRestoredOnTheFxThread(FxRobot robot) {
		robot.interact(() -> live("root(a[a1])"));

		assertThatThrownBy(() -> LayoutRestorer.restore(bento, TestLayoutUtil.snapshot("root(a[a1])"), NO_HOOKS))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("JavaFX application thread");
	}

	private List<DockContainerRootBranch> live(String text) {
		bento = new Bento();
		return TestLayoutUtil.build(bento, text);
	}

	private LoadResult restore(String text) {
		return restore(text, NO_HOOKS);
	}

	private LoadResult restore(String text, PersistenceHooks hooks) {
		try {
			return LayoutRestorer.restore(bento, TestLayoutUtil.snapshot(text), hooks);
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
