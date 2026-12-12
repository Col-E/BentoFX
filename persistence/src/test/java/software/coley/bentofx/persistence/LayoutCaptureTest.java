package software.coley.bentofx.persistence;

import javafx.geometry.Orientation;
import javafx.geometry.Side;
import javafx.scene.Scene;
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
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.gson.GsonLayoutCodec;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.ChildData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.model.RootData;
import software.coley.bentofx.persistence.model.WindowData;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;

/**
 * Tests for {@link LayoutCapture}.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class LayoutCaptureTest {
	private static final PersistenceHooks NO_HOOKS = new PersistenceHooks() {};
	private final List<Stage> stages = new ArrayList<>();
	private Bento bento;
	private DockBuilding builder;
	private WindowStates windowStates;

	@AfterEach
	void closeStages(FxRobot robot) {
		robot.interact(() -> {
			stages.forEach(Stage::close);
			if (windowStates != null)
				windowStates.close();
		});
	}

	@ParameterizedTest
	@MethodSource("dockableFields")
	void dockableField(Field<Dockable, DockableData> field, FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerLeaf leaf = leaf("leaf", "d");
			root("root", leaf);
			field.set().accept(leaf.getDockables().getFirst());

			LeafData data = (LeafData) rootBranch(capture(), 0).children().getFirst();
			assertThat(field.read().apply(data.dockables().getFirst())).isEqualTo(field.expected());
		});
	}

	@ParameterizedTest
	@MethodSource("leafFields")
	void leafField(Field<DockContainerLeaf, LeafData> field, FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerLeaf leaf = leaf("leaf", "a", "b");
			root("root", leaf, leaf("other", "c"));
			field.set().accept(leaf);

			LeafData data = (LeafData) rootBranch(capture(), 0).children().getFirst();
			assertThat(field.read().apply(data)).isEqualTo(field.expected());
		});
	}

	@ParameterizedTest
	@MethodSource("branchFields")
	void branchField(Field<DockContainerBranch, BranchData> field, FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerBranch branch = branch("branch", leaf("a", "a1"), leaf("b", "b1"));
			root("root", branch, leaf("other", "c"));
			field.set().accept(branch);

			BranchData data = (BranchData) rootBranch(capture(), 0).children().getFirst();
			assertThat(field.read().apply(data)).isEqualTo(field.expected());
		});
	}

	@ParameterizedTest
	@MethodSource("rootFields")
	void rootField(Field<DockContainerRootBranch, BranchData> field, FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerRootBranch root = root("root", leaf("a", "a1"), leaf("b", "b1"));
			field.set().accept(root);

			assertThat(field.read().apply(rootBranch(capture(), 0))).isEqualTo(field.expected());
		});
	}

	@Test
	void aRootHasNoResizeFlagOrSize(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			root("root", leaf("a", "a1"));

			BranchData root = rootBranch(capture(), 0);
			assertThat(root.resizableWithParent()).isNull();
			assertThat(root.sizePx()).isNull();
		});
	}

	@Test
	void aCollapsedLeafHasNoSelection(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerLeaf leaf = leaf("leaf", "a", "b");
			DockContainerRootBranch root = root("root", leaf, leaf("other", "c"));
			leaf.setSide(Side.LEFT);

			assertThat(leaf.getSelectedDockable()).isNotNull();
			assertThat(root.setContainerCollapsed(leaf, true)).isTrue();

			LeafData data = (LeafData) rootBranch(capture(), 0).children().getFirst();
			assertThat(data.collapsed()).isTrue();
			assertThat(data.selected()).isNull();
		});
	}

	@Test
	void canSplitIsWhatWasConfigured(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerLeaf touched = leaf("touched", "a");
			touched.setCanSplit(true);
			DockContainerLeaf untouched = leaf("untouched", "b");
			DockContainerLeaf off = leaf("off", "c");
			off.setCanSplit(false);
			root("root", touched, untouched, off);

			List<ChildData> leaves = rootBranch(capture(), 0).children();
			assertThat(leaves).extracting(c -> ((LeafData) c).canSplit()).containsExactly(true, true, false);
		});
	}

	@Test
	void sizesAreAbsentUntilTheFirstLayout(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerLeaf fixed = leaf("fixed", "a");
			DockContainerRootBranch root = root("root", fixed, leaf("flexible", "b"));
			SplitPane.setResizableWithParent(fixed, false);

			List<ChildData> children = rootBranch(capture(), 0).children();
			assertThat(((LeafData) children.getFirst()).sizePx()).as("fixed, not laid out").isNull();
			assertThat(((LeafData) children.getFirst()).uncollapsedSize()).as("not laid out").isNull();
			assertThat(((LeafData) children.get(1)).sizePx()).as("flexible").isNull();
		});
	}

	@Test
	void sizesAreReadOnceLaidOut(FxRobot robot) {
		DockContainerRootBranch[] root = new DockContainerRootBranch[1];
		DockContainerLeaf[] fixed = new DockContainerLeaf[1];
		robot.interact(() -> {
			newBento();
			fixed[0] = leaf("fixed", "a");
			root[0] = root("root", fixed[0], leaf("flexible", "b"));
			SplitPane.setResizableWithParent(fixed[0], false);

			// Its size is along the axis of its side, so for the width of a leaf in a horizontal split the side is left or right.
			fixed[0].setSide(Side.LEFT);
			show(root[0]);
		});
		WaitForAsyncUtils.waitForFxEvents();

		robot.interact(() -> root[0].setContainerSizePx(fixed[0], 250));
		WaitForAsyncUtils.waitForFxEvents();

		robot.interact(() -> {
			List<ChildData> children = rootBranch(capture(), 0).children();
			LeafData fixedData = (LeafData) children.get(0);
			LeafData flexibleData = (LeafData) children.get(1);
			assertThat(fixedData.sizePx()).isCloseTo(250.0, within(1.0));
			assertThat(flexibleData.sizePx()).as("only fixed children have a size").isNull();
			assertThat(fixedData.uncollapsedSize()).as("the live size of an uncollapsed leaf").isCloseTo(250.0, within(1.0));
			assertThat(rootBranch(capture(), 0).dividerPositions()).hasSize(1);
		});
	}

	@Test
	void aTreeIsReadWithItsOrderAndStructure(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerLeaf tools = leaf("tools", "project", "structure");
			tools.setSide(Side.LEFT);
			tools.selectDockable(tools.getDockables().get(1));
			tools.setCanSplit(false);

			DockContainerLeaf editors = leaf("editors", "Main.java");
			DockContainerBranch workspace = branch("workspace", tools, editors);
			workspace.setDividerPositions(0.25);
			SplitPane.setResizableWithParent(tools, false);

			DockContainerLeaf bottom = leaf("bottom", "logs");
			bottom.setSide(Side.BOTTOM);
			bottom.getDockables().getFirst().setTitle("Logs");
			bottom.getDockables().getFirst().setClosable(false);

			DockContainerRootBranch root = root("root", workspace, bottom);
			root.setOrientation(Orientation.VERTICAL);
			root.setDividerPositions(0.8);

			assertThat(json(capture())).isEqualTo(json(expected("""
					[{'id': 'root', 'orientation': 'VERTICAL', 'pruneWhenEmpty': true, 'dividerPositions': [0.8], 'children': [
					  {'type': 'branch', 'id': 'workspace', 'orientation': 'HORIZONTAL', 'pruneWhenEmpty': true,
					   'resizableWithParent': true, 'dividerPositions': [0.25], 'children': [
					    {'type': 'leaf', 'id': 'tools', 'side': 'LEFT', 'collapsed': false, 'selected': 'structure',
					     'canSplit': false, 'pruneWhenEmpty': true, 'resizableWithParent': false, 'dockables': [
					      {'id': 'project', 'title': '', 'dragGroupMask': 0, 'closable': true, 'canBeDragged': true, 'canBeDroppedToNewWindow': true},
					      {'id': 'structure', 'title': '', 'dragGroupMask': 0, 'closable': true, 'canBeDragged': true, 'canBeDroppedToNewWindow': true}]},
					    {'type': 'leaf', 'id': 'editors', 'side': 'TOP', 'collapsed': false, 'selected': 'Main.java',
					     'canSplit': true, 'pruneWhenEmpty': true, 'resizableWithParent': true, 'dockables': [
					      {'id': 'Main.java', 'title': '', 'dragGroupMask': 0, 'closable': true, 'canBeDragged': true, 'canBeDroppedToNewWindow': true}]}]},
					  {'type': 'leaf', 'id': 'bottom', 'side': 'BOTTOM', 'collapsed': false, 'selected': 'logs',
					   'canSplit': true, 'pruneWhenEmpty': true, 'resizableWithParent': true, 'dockables': [
					    {'id': 'logs', 'title': 'Logs', 'dragGroupMask': 0, 'closable': false, 'canBeDragged': true, 'canBeDroppedToNewWindow': true}]}]}]
					""")));
		});
	}

	@Test
	void rootsAreInOrderOfTheirIdentifiers(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			root("charlie", leaf("c", "c1"));
			root("alpha", leaf("a", "a1"));
			root("bravo", leaf("b", "b1"));

			assertThat(capture().roots()).extracting(RootData::id).containsExactly("alpha", "bravo", "charlie");
		});
	}

	@Test
	void capturingAnUnchangedLayoutTwiceGivesEqualSnapshots(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerRootBranch root = root("root", leaf("a", "a1"), leaf("b", "b1"));
			LayoutSnapshot first = capture();
			assertThat(capture()).isEqualTo(first).hasSameHashCodeAs(first);

			root.setDividerPositions(0.2);
			assertThat(capture()).isNotEqualTo(first);
		});
	}

	@Test
	void aCapturedSnapshotSurvivesTheCodec(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerLeaf tools = leaf("tools", "a", "b");
			tools.setSide(Side.LEFT);
			root("root", tools, leaf("other", "c"));
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public void saveDockable(Dockable dockable, Attributes.Builder out) {
					out.put("opened", 3).put("tags", List.of("x", "y"));
				}
			};
			LayoutSnapshot snapshot = capture(hooks);

			assertThat(decode(encode(snapshot))).isEqualTo(snapshot);
		});
	}

	@Test
	void duplicateIdentifiersAreRefused(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			root("root", leaf("same", "a"), leaf("same", "b"));
			assertDuplicateRefused("'same' is used by a leaf, a leaf");
		});
		robot.interact(() -> {
			newBento();
			root("root", leaf("one", "same"), leaf("two", "x"), leaf("same", "y"));
			assertDuplicateRefused("'same' is used by a dockable in the leaf 'one', a leaf");
		});
		robot.interact(() -> {
			newBento();
			root("root", leaf("one", "same"), leaf("two", "same"));
			assertDuplicateRefused("'same' is used by a dockable in the leaf 'one', a dockable in the leaf 'two'");
		});
		robot.interact(() -> {
			newBento();
			root("root", leaf("one", "a"));
			root("other", leaf("two", "root"));

			// Roots are read in order of identifier.
			assertDuplicateRefused("'root' is used by a dockable in the leaf 'two', a root");
		});
	}

	@Test
	void everyDuplicateIsListed(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			root("root", leaf("p", "q"), leaf("p", "q"));
			assertDuplicateRefused("'p'", "'q'");
		});
	}

	@Test
	void hooksAddAttributesToTheItemTheyAreCalledFor(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerLeaf leaf = leaf("leaf", "dock");
			DockContainerBranch branch = branch("branch", leaf("inner", "i"), leaf);
			root("root", branch);

			List<String> calls = new ArrayList<>();
			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public void saveContainer(DockContainer container, Attributes.Builder out) {
					calls.add(container.getIdentifier());
					out.put("kind", container.getClass().getSimpleName());
				}

				@Override
				public void saveDockable(Dockable dockable, Attributes.Builder out) {
					calls.add(dockable.getIdentifier());
					out.put("kind", "dockable");
				}
			};

			BranchData root = rootBranch(capture(hooks), 0);
			assertThat(root.attributes().get("kind")).isEqualTo("DockContainerRootBranch");

			BranchData branchData = (BranchData) root.children().getFirst();
			assertThat(branchData.attributes().get("kind")).isEqualTo("DockContainerBranch");

			LeafData leafData = (LeafData) branchData.children().get(1);
			assertThat(leafData.attributes().get("kind")).isEqualTo("DockContainerLeaf");
			assertThat(leafData.dockables().getFirst().attributes().get("kind")).isEqualTo("dockable");
			assertThat(calls).containsExactlyInAnyOrder("root", "branch", "inner", "i", "leaf", "dock");
		});
	}

	@Test
	void aHookThatThrowsStopsTheCaptureAndNamesTheItem(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			root("root", leaf("leaf", "dock"));

			IllegalStateException failure = new IllegalStateException("boom");
			PersistenceHooks onContainer = new PersistenceHooks() {
				@Override
				public void saveContainer(DockContainer container, Attributes.Builder out) {
					if (container.getIdentifier().equals("leaf"))
						throw failure;
				}
			};
			assertThatThrownBy(() -> LayoutCapture.capture(bento, onContainer, windowStates))
					.isInstanceOf(LayoutPersistenceException.class)
					.hasMessageContainingAll("container 'leaf'", "boom").hasCause(failure);

			PersistenceHooks onDockable = new PersistenceHooks() {
				@Override
				public void saveDockable(Dockable dockable, Attributes.Builder out) {
					throw failure;
				}
			};
			assertThatThrownBy(() -> LayoutCapture.capture(bento, onDockable, windowStates))
					.isInstanceOf(LayoutPersistenceException.class)
					.hasMessageContainingAll("dockable 'dock'", "boom").hasCause(failure);
		});
	}

	@Test
	void anAttributeThatCannotBeSavedIsReportedAsAHookFailure(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			root("root", leaf("leaf", "dock"));

			PersistenceHooks hooks = new PersistenceHooks() {
				@Override
				public void saveDockable(Dockable dockable, Attributes.Builder out) {
					out.put("bad", new Object());
				}
			};
			assertThatThrownBy(() -> LayoutCapture.capture(bento, hooks, windowStates))
					.isInstanceOf(LayoutPersistenceException.class).hasMessageContaining("dockable 'dock'");
		});
	}

	@Test
	void theLayoutMustBeReadOnTheFxThread(FxRobot robot) {
		robot.interact(this::newBento);
		assertThatThrownBy(() -> LayoutCapture.capture(bento, NO_HOOKS, windowStates))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("JavaFX application thread");
	}

	@Test
	void aRootInAWindowIsSavedWithTheWindowState(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerRootBranch inWindow = root("shown", leaf("a", "a1"));
			root("noWindow", leaf("b", "b1"));
			Stage stage = show(inWindow);
			stage.setX(120);
			stage.setY(90);
			stage.setWidth(700);
			stage.setHeight(500);

			LayoutSnapshot snapshot = capture();

			assertThat(snapshot.roots()).extracting(RootData::id).containsExactly("noWindow", "shown");
			assertThat(snapshot.roots().get(0).window()).as("a root that is not in a window").isNull();
			assertThat(snapshot.roots().get(1).window()).isEqualTo(new WindowData(120, 90, 700, 500, false, null));
		});
	}

	@Test
	void aRootInAWindowThatWasNeverShownHasNoWindowState(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			DockContainerRootBranch root = root("root", leaf("a", "a1"));
			Stage stage = new Stage();
			stage.setScene(root.getScene());

			assertThat(capture().roots().getFirst().window()).isNull();
		});
	}

	@Test
	void anEmptyBentoHasAnEmptySnapshot(FxRobot robot) {
		robot.interact(() -> {
			newBento();
			assertThat(capture().roots()).isEmpty();
		});
	}

	private void newBento() {
		bento = new Bento();
		builder = bento.dockBuilding();
		if (windowStates != null)
			windowStates.close();
		windowStates = new WindowStates();
	}

	private DockContainerRootBranch root(String id, DockContainer... children) {
		DockContainerRootBranch root = builder.root(id);
		root.addContainers(children);
		new Scene(root, 800, 600);
		return root;
	}

	private DockContainerLeaf leaf(String id, String... dockables) {
		DockContainerLeaf leaf = builder.leaf(id);
		for (String dockable : dockables)
			leaf.addDockable(builder.dockable(dockable));
		return leaf;
	}

	private DockContainerBranch branch(String id, DockContainer... children) {
		DockContainerBranch branch = builder.branch(id);
		branch.addContainers(children);
		return branch;
	}

	private Stage show(DockContainerRootBranch root) {
		Stage stage = new Stage();
		stage.setScene(root.getScene());
		stage.show();
		stages.add(stage);
		return stage;
	}

	private LayoutSnapshot capture() {
		return capture(NO_HOOKS);
	}

	private LayoutSnapshot capture(PersistenceHooks hooks) {
		try {
			return LayoutCapture.capture(bento, hooks, windowStates);
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private static BranchData rootBranch(LayoutSnapshot snapshot, int index) {
		return snapshot.roots().get(index).branch();
	}

	static Stream<Field<Dockable, DockableData>> dockableFields() {
		return Stream.of(
				new Field<>("title", d -> d.setTitle("A title"), DockableData::title, "A title"),
				new Field<>("dragGroupMask", d -> d.setDragGroupMask(5), DockableData::dragGroupMask, 5),
				new Field<>("closable", d -> d.setClosable(false), DockableData::closable, false),
				new Field<>("canBeDragged", d -> d.setCanBeDragged(false), DockableData::canBeDragged, false),
				new Field<>("canBeDroppedToNewWindow", d -> d.setCanBeDroppedToNewWindow(false), DockableData::canBeDroppedToNewWindow, false)
		);
	}

	static Stream<Field<DockContainerLeaf, LeafData>> leafFields() {
		return Stream.of(
				new Field<>("side", l -> l.setSide(Side.RIGHT), LeafData::side, Side.RIGHT),
				new Field<>("collapsed", l -> {
					// A leaf in a horizontal split can only collapse when its headers are on a side.
					l.setSide(Side.LEFT);
					l.getParentContainer().setContainerCollapsed(l, true);
				}, LeafData::collapsed, true),
				new Field<>("uncollapsedSize", l -> l.setUncollapsedSize(321), LeafData::uncollapsedSize, 321.0),
				new Field<>("selected", l -> l.selectDockable(l.getDockables().get(1)), LeafData::selected, "b"),
				new Field<>("canSplit", l -> l.setCanSplit(false), LeafData::canSplit, false),
				new Field<>("pruneWhenEmpty", l -> l.setPruneWhenEmpty(false), LeafData::pruneWhenEmpty, false),
				new Field<>("resizableWithParent", l -> SplitPane.setResizableWithParent(l, false), LeafData::resizableWithParent, false)
		);
	}

	static Stream<Field<DockContainerBranch, BranchData>> branchFields() {
		return Stream.of(
				new Field<>("orientation", b -> b.setOrientation(Orientation.VERTICAL), BranchData::orientation, Orientation.VERTICAL),
				new Field<>("dividerPositions", b -> b.setDividerPositions(0.3), BranchData::dividerPositions, List.of(0.3)),
				new Field<>("pruneWhenEmpty", b -> b.setPruneWhenEmpty(false), BranchData::pruneWhenEmpty, false),
				new Field<>("resizableWithParent", b -> SplitPane.setResizableWithParent(b, false), BranchData::resizableWithParent, false)
		);
	}

	static Stream<Field<DockContainerRootBranch, BranchData>> rootFields() {
		return Stream.of(
				new Field<>("orientation", r -> r.setOrientation(Orientation.VERTICAL), BranchData::orientation, Orientation.VERTICAL),
				new Field<>("dividerPositions", r -> r.setDividerPositions(0.7), BranchData::dividerPositions, List.of(0.7)),
				new Field<>("pruneWhenEmpty", r -> r.setPruneWhenEmpty(false), BranchData::pruneWhenEmpty, false)
		);
	}

	private static LayoutSnapshot expected(String rootsJson) {
		String json = "{'version': {'major': 1, 'minor': 0}, 'roots': " + rootsJson + "}";
		return decode(json.replace('\'', '"').getBytes(StandardCharsets.UTF_8));
	}

	private static LayoutSnapshot decode(byte[] bytes) {
		try {
			return new GsonLayoutCodec().read(new ByteArrayInputStream(bytes));
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private static byte[] encode(LayoutSnapshot snapshot) {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			new GsonLayoutCodec().write(snapshot, out);
			return out.toByteArray();
		} catch (LayoutPersistenceException e) {
			throw new AssertionError(e);
		}
	}

	private static String json(LayoutSnapshot snapshot) {
		return new String(encode(snapshot), StandardCharsets.UTF_8);
	}

	private void assertDuplicateRefused(String... mentioned) {
		assertThatThrownBy(() -> LayoutCapture.capture(bento, NO_HOOKS, windowStates))
				.isInstanceOf(LayoutPersistenceException.class)
				.hasMessageContainingAll(mentioned);
	}

	private record Field<L, D>(String name, Consumer<L> set, Function<D, Object> read, Object expected) {
		@Override
		public String toString() {
			return name;
		}
	}
}
