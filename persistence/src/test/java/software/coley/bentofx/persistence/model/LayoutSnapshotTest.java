package software.coley.bentofx.persistence.model;

import javafx.geometry.Orientation;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link LayoutSnapshot} and related data classes.
 */
class LayoutSnapshotTest {
	@Test
	void separatelyBuiltSnapshotsAreEqual() {
		assertThat(snapshot()).isEqualTo(snapshot()).hasSameHashCodeAs(snapshot());
	}

	@Test
	void aChangeDeepInTheTreeMakesSnapshotsUnequal() {
		LayoutSnapshot a = snapshot();
		LeafData changed = leaf("tools", "b", dockable("a"), dockable("b"));
		BranchData split = branch("split", List.of(0.25), changed, leaf("editors", null, dockable("c")));
		LayoutSnapshot b = new LayoutSnapshot(FormatVersion.CURRENT,
				List.of(new RootData(rootBranch("root", List.of(), split), a.roots().getFirst().window())));
		assertThat(a).isNotEqualTo(b);
	}

	@Test
	void listsAreCopiedAndUnmodifiable() {
		List<RootData> source = new ArrayList<>(snapshot().roots());
		LayoutSnapshot snapshot = new LayoutSnapshot(FormatVersion.CURRENT, source);
		source.clear();
		assertThat(snapshot.roots()).hasSize(1);
		assertThatThrownBy(() -> snapshot.roots().clear()).isInstanceOf(UnsupportedOperationException.class);

		List<DockableData> dockables = new ArrayList<>(List.of(dockable("a")));
		LeafData leaf = new LeafData("l", null, null, null, null, null, dockables, null, null, null, Attributes.empty());
		dockables.add(dockable("b"));
		assertThat(leaf.dockables()).hasSize(1);

		List<Double> dividers = new ArrayList<>(List.of(0.5));
		BranchData branch = branch("b", dividers, leaf("x", null), leaf("y", null));
		dividers.set(0, 0.9);
		assertThat(branch.dividerPositions()).containsExactly(0.5);
		assertThatThrownBy(() -> branch.dividerPositions().add(0.1)).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void identifiersAreUniqueAcrossContainersDockablesAndRoots() {
		// leaf and dockable, in either order
		assertDuplicate("same", leaf("same", null, dockable("a")), leaf("other", null, dockable("same")));
		assertDuplicate("same", leaf("one", null, dockable("same")), leaf("same", null));
		// two dockables
		assertDuplicate("same", leaf("one", null, dockable("same")), leaf("other", null, dockable("same")));
		// two leaves
		assertDuplicate("same", leaf("same", null), leaf("same", null));
		// root and a leaf inside another root
		assertThatThrownBy(() -> new LayoutSnapshot(FormatVersion.CURRENT, List.of(
				new RootData(rootBranch("r", List.of(), leaf("l", null)), null),
				new RootData(rootBranch("r2", List.of(), leaf("r", null)), null))))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("r");
	}

	@Test
	void identifiersMustNotBeBlank() {
		assertThatThrownBy(() -> dockable("")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> dockable("  ")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> leaf("", null)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> branch("", List.of())).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void dividerCountMustMatchChildCount() {
		LeafData a = leaf("a", null), b = leaf("b", null), c = leaf("c", null);
		assertThat(branch("ok3", List.of(0.3, 0.6), a, b, c).dividerPositions()).hasSize(2);
		assertThat(branch("ok1", List.of(), a).dividerPositions()).isEmpty();
		assertThat(branch("ok0", List.of()).dividerPositions()).isEmpty();
		assertThat(branch("absent", null, a, b).dividerPositions()).isNull();
		assertThatThrownBy(() -> branch("few", List.of(0.5), a, b, c)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> branch("many", List.of(0.1, 0.5), a, b)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> branch("none", List.of(0.1))).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void dividerPositionsAreFractions() {
		LeafData a = leaf("a", null), b = leaf("b", null);
		assertThat(branch("edges", List.of(0.0), a, b).dividerPositions()).containsExactly(0.0);
		assertThat(branch("edges", List.of(1.0), a, b).dividerPositions()).containsExactly(1.0);
		for (double bad : new double[]{-0.001, 1.001, Double.NaN, Double.POSITIVE_INFINITY})
			assertThatThrownBy(() -> branch("bad", List.of(bad), a, b)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void sizesMustBeFiniteAndNotNegative() {
		for (double bad : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
			assertThatThrownBy(() -> new BranchData("b", null, null, List.of(), null, null, bad, Attributes.empty()))
					.isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> new LeafData("l", null, null, null, null, null, List.of(), null, null, bad, Attributes.empty()))
					.isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> new WindowData(0, 0, bad, 10, false, null)).isInstanceOf(IllegalArgumentException.class);
			assertThatThrownBy(() -> new WindowData(0, 0, 10, bad, false, null)).isInstanceOf(IllegalArgumentException.class);
		}
		assertThat(new BranchData("b", null, null, List.of(), null, null, 0.0, Attributes.empty()).sizePx()).isZero();
		assertThat(new WindowData(-5, -5, 0, 0, false, null).x()).isEqualTo(-5);
		assertThatThrownBy(() -> new WindowData(Double.NaN, 0, 1, 1, false, null)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new WindowData(0, Double.POSITIVE_INFINITY, 1, 1, false, null)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void uncollapsedSizeMustBePositive() {
		for (double bad : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY})
			assertThatThrownBy(() -> new LeafData("l", null, null, bad, null, null, List.of(), null, null, null, Attributes.empty()))
					.isInstanceOf(IllegalArgumentException.class);
		assertThat(new LeafData("l", null, null, 0.5, null, null, List.of(), null, null, null, Attributes.empty()).uncollapsedSize()).isEqualTo(0.5);
	}

	@Test
	void selectionMustBeADockableOfTheLeaf() {
		assertThat(leaf("l", "a", dockable("a")).selected()).isEqualTo("a");
		assertThat(leaf("l", null, dockable("a")).selected()).isNull();
		assertThatThrownBy(() -> leaf("l", "z", dockable("a"))).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("z");
		assertThatThrownBy(() -> leaf("l", "a")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void screenBoundsAreOnlyForAMaximizedWindow() {
		Rectangle2D screen = new Rectangle2D(0, 0, 1920, 1040);
		assertThat(new WindowData(0, 0, 10, 10, true, screen).screenBounds()).isEqualTo(screen);
		assertThat(new WindowData(0, 0, 10, 10, true, null).screenBounds()).isNull();
		assertThatThrownBy(() -> new WindowData(0, 0, 10, 10, false, screen)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void aRootHasNoParentSoNoSizeOrResizeFlag() {
		assertThat(new RootData(rootBranch("r", List.of()), null).id()).isEqualTo("r");
		assertThatThrownBy(() -> new RootData(branch("r", List.of()), null)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new RootData(new BranchData("r", null, null, List.of(), null, null, 100.0, Attributes.empty()), null))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@SuppressWarnings("DataFlowIssue")
		// Intentionally passing null to test input validation
	void nullsAreRefusedWhereTheyAreNotAllowed() {
		assertThatThrownBy(() -> new LayoutSnapshot(null, List.of())).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new LayoutSnapshot(FormatVersion.CURRENT, null)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new DockableData("d", null, null, null, null, null, null)).isInstanceOf(IllegalArgumentException.class);
		List<DockableData> withNull = new ArrayList<>();
		withNull.add(null);
		assertThatThrownBy(() -> new LeafData("l", null, null, null, null, null, withNull, null, null, null, Attributes.empty()))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void everyNullableFieldMayBeAbsent() {
		LeafData leaf = new LeafData("l", null, null, null, null, null, List.of(), null, null, null, Attributes.empty());
		BranchData branch = new BranchData("b", null, null, List.of(leaf), null, null, null, Attributes.empty());
		DockableData dockable = new DockableData("d", null, null, null, null, null, Attributes.empty());
		assertThat(new LayoutSnapshot(FormatVersion.CURRENT, List.of(new RootData(branch, null))).roots()).hasSize(1);
		assertThat(dockable.title()).isNull();
	}

	private static DockableData dockable(String id) {
		return new DockableData(id, "Title " + id, 3, true, false, true, Attributes.empty());
	}

	private static LeafData leaf(String id, String selected, DockableData... dockables) {
		return new LeafData(id, Side.LEFT, false, 250.0, selected, true, List.of(dockables),
				true, false, 250.0, Attributes.builder().put("leaf", id).build());
	}

	private static BranchData branch(String id, List<Double> dividers, ChildData... children) {
		return new BranchData(id, Orientation.HORIZONTAL, dividers, List.of(children), false, true, null, Attributes.empty());
	}

	private static BranchData rootBranch(String id, List<Double> dividers, ChildData... children) {
		return new BranchData(id, Orientation.VERTICAL, dividers, List.of(children), false, null, null, Attributes.empty());
	}

	private static LayoutSnapshot snapshot() {
		LeafData tools = leaf("tools", "a", dockable("a"), dockable("b"));
		LeafData editors = leaf("editors", null, dockable("c"));
		BranchData split = branch("split", List.of(0.25), tools, editors);
		WindowData window = new WindowData(10, -20, 800, 600, true, new Rectangle2D(0, 0, 1920, 1040));
		return new LayoutSnapshot(FormatVersion.CURRENT, List.of(new RootData(rootBranch("root", List.of(), split), window)));
	}

	private static void assertDuplicate(String id, ChildData first, ChildData second) {
		assertThatThrownBy(() -> new LayoutSnapshot(FormatVersion.CURRENT,
				List.of(new RootData(rootBranch("root", List.of(0.5), first, second), null))))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining(id);
	}
}
