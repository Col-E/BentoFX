package software.coley.bentofx.persistence;

import javafx.geometry.Orientation;
import javafx.geometry.Side;
import javafx.scene.control.SplitPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;
import software.coley.bentofx.Bento;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.util.TestLayoutUtil;
import software.coley.bentofx.persistence.util.TestRestore;
import software.coley.bentofx.persistence.util.TestLayoutUtil.Edit;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;

/**
 * Tests for the state that {@link LayoutRestorer} applies to the items it has put in place.
 * Layouts are written as text, see {@link TestLayoutUtil}.
 *
 * @see LayoutRestorerTest
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class LayoutRestorerStateTest {
	private static final PersistenceHooks NO_HOOKS = new PersistenceHooks() {};
	private final List<Stage> stages = new ArrayList<>();
	private Bento bento;

	@AfterEach
	void closeStages(FxRobot robot) {
		robot.interact(() -> stages.forEach(Stage::close));
	}

	@ParameterizedTest
	@MethodSource("fields")
	void savedField(Field field, FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, field.live());
			LayoutSnapshot snapshot = field.save().apply(TestLayoutUtil.edit(field.live())).get();

			restore(snapshot, NO_HOOKS);

			assertThat(field.read().apply(bento)).isEqualTo(field.expected());
		});
	}

	@Test
	void whatIsSavedWinsOverWhatTheApplicationMade(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],b[b1])");
			Dockable a1 = dockable(bento, "a1");
			a1.setClosable(false);
			a1.setTitle("Application title");
			leaf(bento, "a").setSide(Side.BOTTOM);

			restore(TestLayoutUtil.edit("root(a[a1],b[b1])")
					.dockable("a1", d -> d.withClosable(true).withTitle("Saved title"))
					.leaf("a", l -> l.withSide(Side.LEFT)));

			assertThat(a1.isClosable()).isTrue();
			assertThat(a1.getTitle()).isEqualTo("Saved title");
			assertThat(leaf(bento, "a").getSide()).isEqualTo(Side.LEFT);
		});
	}

	@Test
	void aFieldThatIsNotSavedLeavesTheLiveValueAlone(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],b[b1])");
			Dockable a1 = dockable(bento, "a1");
			a1.setClosable(false);
			a1.setTitle("Application title");
			a1.setDragGroupMask(9);
			DockContainerLeaf a = leaf(bento, "a");
			a.setSide(Side.BOTTOM);
			a.setCanSplit(false);
			a.setPruneWhenEmpty(false);
			branch(bento, "root").setOrientation(Orientation.VERTICAL);

			// Nothing is saved but where things are.
			restore(TestLayoutUtil.edit("root(a[a1],b[b1])"));

			assertThat(a1.isClosable()).isFalse();
			assertThat(a1.getTitle()).isEqualTo("Application title");
			assertThat(a1.getDragGroupMask()).isEqualTo(9);
			assertThat(a.getSide()).isEqualTo(Side.BOTTOM);
			assertThat(a.canSplitProperty().get()).isFalse();
			assertThat(a.doPruneWhenEmpty()).isFalse();
			assertThat(branch(bento, "root").getOrientation()).isEqualTo(Orientation.VERTICAL);
		});
	}

	@Test
	void stateIsAppliedToItemsThatWereMadeAndThoseThatAreBare(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1])");

			restore(TestLayoutUtil.edit("root(a[a1],n(m[x],o[y]))")
					.leaf("m", l -> l.withSide(Side.RIGHT))
					.branch("n", n -> n.withOrientation(Orientation.VERTICAL))
					.dockable("x", d -> d.withTitle("Saved").withClosable(false)));

			assertThat(leaf(bento, "m").getSide()).isEqualTo(Side.RIGHT);
			assertThat(branch(bento, "n").getOrientation()).isEqualTo(Orientation.VERTICAL);
			assertThat(dockable(bento, "x").getTitle()).isEqualTo("Saved");
			assertThat(dockable(bento, "x").isClosable()).isFalse();
			assertThat(PersistenceKeys.isBare(dockable(bento, "x"))).as("still bare").isTrue();
		});
	}

	@Test
	void theSelectedDockableIsSelected(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1,a2,a3],b[b1])");

			restore(TestLayoutUtil.edit("root(a[a3,a1,a2],b[b1])").leaf("a", l -> l.withSelected("a1")));

			assertThat(leaf(bento, "a").getSelectedDockable().getIdentifier()).isEqualTo("a1");
		});
	}

	@Test
	void aCollapsedLeafHasNoSelection(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1,a2],b[b1])");

			// It is selected first, and collapsing clears the selection.
			restore(TestLayoutUtil.edit("root(a[a1,a2],b[b1])")
					.leaf("a", l -> l.withSide(Side.LEFT).withSelected("a2").withCollapsed(true)));

			assertThat(leaf(bento, "a").isCollapsed()).isTrue();
			assertThat(leaf(bento, "a").getSelectedDockable()).isNull();
		});
	}

	@Test
	void aCollapseThatIsRefusedIsReported(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],m[m1],c[c1])");

			// Only the first or last leaf of a split can collapse.
			LoadResult result = restore(TestLayoutUtil.edit("root(a[a1],m[m1],c[c1])")
					.leaf("m", l -> l.withSide(Side.LEFT).withCollapsed(true)));

			assertThat(leaf(bento, "m").isCollapsed()).isFalse();
			assertThat(result.warnings()).singleElement().asString().contains("'m'", "collapsed");
		});
	}

	@Test
	void aLeafThatIsToBeUncollapsedIsUncollapsed(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],b[b1])");
			DockContainerLeaf a = leaf(bento, "a");
			a.setSide(Side.LEFT);
			branch(bento, "root").setContainerCollapsed(a, true);
			assertThat(a.isCollapsed()).isTrue();

			restore(TestLayoutUtil.edit("root(a[a1],b[b1])").leaf("a", l -> l.withCollapsed(false)));

			assertThat(a.isCollapsed()).isFalse();
		});
	}

	@Test
	void aLeafThatIsAlreadyAsSavedIsNotAskedToCollapseAgain(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],b[b1])");
			DockContainerLeaf a = leaf(bento, "a");
			a.setSide(Side.LEFT);
			branch(bento, "root").setContainerCollapsed(a, true);

			// Core refuses to collapse what is collapsed, which would be reported as a failure.
			LoadResult collapsed = restore(TestLayoutUtil.edit("root(a[a1],b[b1])").leaf("a", l -> l.withCollapsed(true)));
			LoadResult notCollapsed = restore(TestLayoutUtil.edit("root(a[a1],b[b1])").leaf("b", l -> l.withCollapsed(false)));

			assertThat(collapsed.warnings()).isEmpty();
			assertThat(notCollapsed.warnings()).isEmpty();
			assertThat(a.isCollapsed()).isTrue();
		});
	}

	@Test
	void theHookIsCalledOncePerItemBeforeAnythingIsApplied(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1,a2],X(b[b1],c[c1]))");
			leaf(bento, "a").setSide(Side.BOTTOM);
			dockable(bento, "a1").setTitle("before");
			List<String> calls = new ArrayList<>();
			List<String> seen = new ArrayList<>();
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public BranchData beforeApply(DockContainerBranch container, BranchData data) {
					calls.add("branch " + container.getIdentifier());
					return data;
				}

				@Override
				public LeafData beforeApply(DockContainerLeaf container, LeafData data) {
					calls.add("leaf " + container.getIdentifier());
					if (container.getIdentifier().equals("a"))
						seen.add("side " + container.getSide());
					return data;
				}

				@Override
				public DockableData beforeApply(Dockable dockable, DockableData data) {
					calls.add("dockable " + dockable.getIdentifier());
					if (dockable.getIdentifier().equals("a1"))
						seen.add("title " + dockable.getTitle());
					return data;
				}
			};

			restore(TestLayoutUtil.edit("root(a[a1,a2],X(b[b1],c[c1]),n(m[x],o[y]))")
					.leaf("a", l -> l.withSide(Side.RIGHT))
					.dockable("a1", d -> d.withTitle("after")).get(), hooks);

			assertThat(calls).containsExactlyInAnyOrder("branch root", "branch X", "branch n",
					"leaf a", "leaf b", "leaf c", "leaf m", "leaf o",
					"dockable a1", "dockable a2", "dockable b1", "dockable c1", "dockable x", "dockable y");
			assertThat(seen).as("what was live when the hook was called").containsExactly("side BOTTOM", "title before");
			assertThat(leaf(bento, "a").getSide()).isEqualTo(Side.RIGHT);
			assertThat(dockable(bento, "a1").getTitle()).isEqualTo("after");
		});
	}

	@Test
	void aHookCanChangeWhatIsApplied(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1,a2],b[b1])");
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public LeafData beforeApply(DockContainerLeaf container, LeafData data) {
					// The application has changed what it wants since this was saved.
					return container.getIdentifier().equals("a") ? data.withSide(Side.BOTTOM).withSelected("a2") : data;
				}

				@Override
				public DockableData beforeApply(Dockable dockable, DockableData data) {
					return data.withClosable(false).withTitle(null);
				}
			};

			restore(TestLayoutUtil.edit("root(a[a1,a2],b[b1])")
					.leaf("a", l -> l.withSide(Side.LEFT).withSelected("a1"))
					.dockable("a1", d -> d.withClosable(true).withTitle("Saved title")).get(), hooks);

			assertThat(leaf(bento, "a").getSide()).isEqualTo(Side.BOTTOM);
			assertThat(leaf(bento, "a").getSelectedDockable().getIdentifier()).isEqualTo("a2");
			assertThat(dockable(bento, "a1").isClosable()).isFalse();
			assertThat(dockable(bento, "a1").getTitle()).as("dropped, so as it was").isEmpty();
		});
	}

	@Test
	void aHookThatGivesNullAppliesNoStateButTheItemIsStillPlaced(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],b[b1])");
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public LeafData beforeApply(DockContainerLeaf container, LeafData data) {
					return container.getIdentifier().equals("a") ? null : data;
				}

				@Override
				public DockableData beforeApply(Dockable dockable, DockableData data) {
					return dockable.getIdentifier().equals("a1") ? null : data;
				}

				@Override
				public BranchData beforeApply(DockContainerBranch container, BranchData data) {
					return null;
				}
			};

			restore(TestLayoutUtil.edit("root(b[b1,a1],a[a2])")
					.leaf("a", l -> l.withSide(Side.RIGHT)).leaf("b", l -> l.withSide(Side.RIGHT))
					.dockable("a1", d -> d.withClosable(false)).dockable("b1", d -> d.withClosable(false))
					.branch("root", r -> r.withOrientation(Orientation.VERTICAL)).get(), hooks);

			assertThat(TestLayoutUtil.shape(bento)).isEqualTo("root(b[b1,a1],a[a2])");
			assertThat(leaf(bento, "a").getSide()).as("skipped").isNotEqualTo(Side.RIGHT);
			assertThat(leaf(bento, "b").getSide()).isEqualTo(Side.RIGHT);
			assertThat(dockable(bento, "a1").isClosable()).as("skipped").isTrue();
			assertThat(dockable(bento, "b1").isClosable()).isFalse();
			assertThat(branch(bento, "root").getOrientation()).as("skipped").isEqualTo(Orientation.HORIZONTAL);
		});
	}

	@Test
	void aHookThatThrowsStopsTheLoadAndNamesTheItem(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],b[b1])");
			IllegalStateException failure = new IllegalStateException("boom");
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public DockableData beforeApply(Dockable dockable, DockableData data) {
					throw failure;
				}
			};

			assertThatThrownBy(() -> TestRestore.restore(bento, TestLayoutUtil.snapshot("root(a[a1],b[b1])"), hooks))
					.isInstanceOf(LayoutPersistenceException.class)
					.hasMessageContainingAll("dockable 'a1'", "boom").hasCause(failure);
		});
	}

	@Test
	void aLeafCollapsedBeforeTheFirstLayoutReturnsToItsSavedSize(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],b[b1],c[c1])");
			restore(TestLayoutUtil.edit("root(a[a1],b[b1],c[c1])")
					.leaf("a", l -> l.withSide(Side.LEFT).withUncollapsedSize(300.0).withCollapsed(true)));
			assertThat(leaf(bento, "a").isCollapsed()).isTrue();

			// The window is only shown now. Nothing has been laid out yet, so it could not have been remembered.
			show(root());
		});
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> {
			assertThat(leaf(bento, "a").getWidth()).as("collapsed to its headers").isLessThan(100);
			root().setContainerCollapsed(leaf(bento, "a"), false);
		});
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> assertThat(leaf(bento, "a").getWidth()).isCloseTo(300.0, within(1.5)));
	}

	@Test
	void aFixedSizeIsKeptWhenTheWindowIsResized(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],b[b1])");
			restore(TestLayoutUtil.edit("root(a[a1],b[b1])")
					.leaf("a", l -> l.withResizableWithParent(false).withSizePx(250.0)));
			show(root());
		});
		WaitForAsyncUtils.waitForFxEvents();
		double[] flexible = new double[1];
		robot.interact(() -> {
			assertThat(leaf(bento, "a").getWidth()).isCloseTo(250.0, within(1.5));
			flexible[0] = leaf(bento, "b").getWidth();
			stages.getFirst().setWidth(1100);
		});
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> {
			assertThat(leaf(bento, "a").getWidth()).as("fixed").isCloseTo(250.0, within(1.5));
			assertThat(leaf(bento, "b").getWidth()).as("flexible").isGreaterThan(flexible[0] + 200);
		});
	}

	@Test
	void aChildInTheMiddleCanHaveAFixedSize(FxRobot robot) {
		robot.interact(() -> {
			bento = new Bento();
			TestLayoutUtil.build(bento, "root(a[a1],m[m1],c[c1])");
			restore(TestLayoutUtil.edit("root(a[a1],m[m1],c[c1])")
					.leaf("m", l -> l.withResizableWithParent(false).withSizePx(180.0)));
			show(root());
		});
		WaitForAsyncUtils.waitForFxEvents();
		robot.interact(() -> assertThat(leaf(bento, "m").getWidth()).isCloseTo(180.0, within(1.5)));
	}

	@Test
	void theLayoutIsTheSameWhetherTheWindowWasShownBeforeOrAfterTheRestore(FxRobot robot) {
		String text = "root(a[a1,a2],b[b1],c[c1])";
		Edit edit = TestLayoutUtil.edit(text)
				.leaf("a", l -> l.withSide(Side.LEFT).withSelected("a2").withResizableWithParent(false).withSizePx(220.0))
				.leaf("c", l -> l.withSide(Side.RIGHT).withCollapsed(true).withUncollapsedSize(240.0))
				.leaf("b", l -> l.withCanSplit(false))
				.dockable("a1", d -> d.withTitle("One").withClosable(false));
		double[] widths = new double[2];
		for (int shownFirst = 0; shownFirst < 2; shownFirst++) {
			int variant = shownFirst;
			robot.interact(() -> {
				bento = new Bento();
				TestLayoutUtil.build(bento, text);
				if (variant == 1)
					show(root());
				restore(edit);
				if (variant == 0)
					show(root());
			});
			WaitForAsyncUtils.waitForFxEvents();
			robot.interact(() -> {
				DockContainerLeaf a = leaf(bento, "a"), c = leaf(bento, "c");
				assertThat(a.getSelectedDockable().getIdentifier()).isEqualTo("a2");
				assertThat(dockable(bento, "a1").getTitle()).isEqualTo("One");
				assertThat(dockable(bento, "a1").isClosable()).isFalse();
				assertThat(leaf(bento, "b").canSplitProperty().get()).isFalse();
				assertThat(c.isCollapsed()).isTrue();
				assertThat(a.getWidth()).isCloseTo(220.0, within(1.5));
				widths[variant] = leaf(bento, "b").getWidth();
				stages.getLast().close();
			});
		}
		assertThat(widths[0]).as("the same share of the window left for the leaf in the middle").isCloseTo(widths[1], within(2.0));
	}

	private static Field field(String name, String live, Function<Edit, Edit> save, Function<Bento, Object> read, Object expected) {
		return new Field(name, live, save, read, expected);
	}

	private static DockContainerLeaf leaf(Bento bento, String id) {
		return (DockContainerLeaf) bento.search().container(id).tailContainer();
	}

	private static DockContainerBranch branch(Bento bento, String id) {
		return (DockContainerBranch) bento.search().container(id).tailContainer();
	}

	private static Dockable dockable(Bento bento, String id) {
		return bento.search().dockable(id).dockable();
	}

	static Stream<Field> fields() {
		String leaves = "root(a[a1,a2],b[b1])";
		String nested = "root(X(a[a1],b[b1]),c[c1])";
		return Stream.of(
				field("dockable title", leaves, e -> e.dockable("a1", d -> d.withTitle("A title")), b -> dockable(b, "a1").getTitle(), "A title"),
				field("dockable dragGroupMask", leaves, e -> e.dockable("a1", d -> d.withDragGroupMask(5)), b -> dockable(b, "a1").getDragGroupMask(), 5),
				field("dockable closable", leaves, e -> e.dockable("a1", d -> d.withClosable(false)), b -> dockable(b, "a1").isClosable(), false),
				field("dockable canBeDragged", leaves, e -> e.dockable("a1", d -> d.withCanBeDragged(false)), b -> dockable(b, "a1").isCanBeDragged(), false),
				field("dockable canBeDroppedToNewWindow", leaves, e -> e.dockable("a1", d -> d.withCanBeDroppedToNewWindow(false)), b -> dockable(b, "a1").isCanBeDroppedToNewWindow(), false),
				field("leaf side", leaves, e -> e.leaf("a", l -> l.withSide(Side.RIGHT)), b -> leaf(b, "a").getSide(), Side.RIGHT),
				field("leaf canSplit", leaves, e -> e.leaf("a", l -> l.withCanSplit(false)), b -> leaf(b, "a").canSplitProperty().get(), false),
				field("leaf pruneWhenEmpty", leaves, e -> e.leaf("a", l -> l.withPruneWhenEmpty(false)), b -> leaf(b, "a").doPruneWhenEmpty(), false),
				field("leaf resizableWithParent", leaves, e -> e.leaf("a", l -> l.withResizableWithParent(false)), b -> SplitPane.isResizableWithParent(leaf(b, "a")), false),
				field("leaf selected", leaves, e -> e.leaf("a", l -> l.withSelected("a2")), b -> leaf(b, "a").getSelectedDockable().getIdentifier(), "a2"),
				field("leaf uncollapsedSize", leaves, e -> e.leaf("a", l -> l.withUncollapsedSize(321.0)), b -> leaf(b, "a").getUncollapsedSize(), 321.0),
				field("leaf collapsed", leaves, e -> e.leaf("a", l -> l.withSide(Side.LEFT).withCollapsed(true)), b -> leaf(b, "a").isCollapsed(), true),
				field("branch orientation", nested, e -> e.branch("X", x -> x.withOrientation(Orientation.VERTICAL)), b -> branch(b, "X").getOrientation(), Orientation.VERTICAL),
				field("branch pruneWhenEmpty", nested, e -> e.branch("X", x -> x.withPruneWhenEmpty(false)), b -> branch(b, "X").doPruneWhenEmpty(), false),
				field("branch resizableWithParent", nested, e -> e.branch("X", x -> x.withResizableWithParent(false)), b -> SplitPane.isResizableWithParent(branch(b, "X")), false),
				field("branch dividerPositions", nested, e -> e.branch("X", x -> x.withDividerPositions(List.of(0.3))), b -> branch(b, "X").getDividerPositions()[0], 0.3),
				field("root orientation", leaves, e -> e.branch("root", r -> r.withOrientation(Orientation.VERTICAL)), b -> branch(b, "root").getOrientation(), Orientation.VERTICAL),
				field("root pruneWhenEmpty", leaves, e -> e.branch("root", r -> r.withPruneWhenEmpty(false)), b -> branch(b, "root").doPruneWhenEmpty(), false),
				field("root dividerPositions", leaves, e -> e.branch("root", r -> r.withDividerPositions(List.of(0.7))), b -> branch(b, "root").getDividerPositions()[0], 0.7)
		);
	}

	private LoadResult restore(LayoutSnapshot snapshot, PersistenceHooks hooks) {
		try {
			return TestRestore.restore(bento, snapshot, hooks);
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private LoadResult restore(Edit edit) {
		return restore(edit.get(), NO_HOOKS);
	}

	private void show(DockContainerRootBranch root) {
		Stage stage = new Stage();
		stage.setScene(root.getScene());
		stage.setWidth(800);
		stage.setHeight(600);
		stage.show();
		stages.add(stage);
	}

	private DockContainerRootBranch root() {
		return (DockContainerRootBranch) bento.search().container("root").tailContainer();
	}

	private record Field(String name, String live, Function<Edit, Edit> save, Function<Bento, Object> read,
	                     Object expected) {
		@Override
		public String toString() {
			return name;
		}
	}
}
