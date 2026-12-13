package software.coley.bentofx.persistence.util;

import javafx.scene.Scene;
import software.coley.bentofx.Bento;
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.ChildData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.FormatVersion;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.model.RootData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Utility for building and reading layouts in a shorthand string format. Examples:
 * <ul>
 *     <li>{@code root1(leaf1[dockable1,dockable2],leaf2[dockable3]);root2(leaf3[dockable4])}</li>
 *     <li>{@code root1(leaf1[dockable1,dockable2],branch1(leaf2[dockable3],leaf3[dockable4]))}</li>
 * </ul>
 *
 * @author Matt Coley
 */
public final class TestLayoutUtil {
	private final String text;
	private int position;

	/**
	 * @param text
	 * 		Text of the layout.
	 */
	private TestLayoutUtil(String text) {
		this.text = text.replace(" ", "");
	}

	/**
	 * @param text
	 * 		Text of the layout.
	 *
	 * @return A snapshot of the layouts in the text, which has nothing in it but the structure.
	 */
	public static LayoutSnapshot snapshot(String text) {
		TestLayoutUtil parser = new TestLayoutUtil(text);
		List<RootData> roots = new ArrayList<>();
		do {
			ChildData root = parser.container();
			if (!(root instanceof BranchData branch))
				throw new IllegalArgumentException("A root must be a branch: " + root.id());
			roots.add(new RootData(branch, null));
		} while (parser.accept(';'));
		parser.end();
		return new LayoutSnapshot(FormatVersion.CURRENT, roots);
	}

	/**
	 * @param bento
	 * 		Instance to read the layout of.
	 * @param text
	 * 		Text of the layout.
	 *
	 * @return Live layout of the text, with nothing in it but the structure.
	 */
	public static List<DockContainerRootBranch> build(Bento bento, String text) {
		List<DockContainerRootBranch> roots = new ArrayList<>();
		for (RootData data : snapshot(text).roots()) {
			DockContainerRootBranch root = bento.dockBuilding().root(data.id());
			data.branch().children().forEach(child -> root.addContainer(buildChild(bento.dockBuilding(), child)));
			new Scene(root, 800, 600);
			roots.add(root);
		}
		return roots;
	}

	/**
	 * @param bento
	 * 		Instance to read the layout of.
	 *
	 * @return The structure of all the roots, in order of their identifiers.
	 *
	 * @see #shape(DockContainer)
	 */
	public static String shape(Bento bento) {
		return bento.getRootContainers().stream()
				.sorted(java.util.Comparator.comparing(DockContainerRootBranch::getIdentifier))
				.map(TestLayoutUtil::shape).collect(Collectors.joining(";"));
	}

	/**
	 * @param container
	 * 		Live container to describe.
	 *
	 * @return The structure of a live container, in a shorthand string format.
	 */
	public static String shape(DockContainer container) {
		return switch (container) {
			case DockContainerBranch branch -> branch.getIdentifier() + branch.getChildContainers().stream()
					.map(TestLayoutUtil::shape).collect(Collectors.joining(",", "(", ")"));
			case DockContainerLeaf leaf -> leaf.getIdentifier() + leaf.getDockables().stream()
					.map(Dockable::getIdentifier).collect(Collectors.joining(",", "[", "]"));
		};
	}

	private static DockContainer buildChild(DockBuilding builder, ChildData data) {
		return switch (data) {
			case BranchData branch -> {
				DockContainerBranch live = builder.branch(branch.id());
				branch.children().forEach(child -> live.addContainer(buildChild(builder, child)));
				yield live;
			}
			case LeafData leaf -> {
				DockContainerLeaf live = builder.leaf(leaf.id());
				leaf.dockables().forEach(d -> live.addDockable(builder.dockable(d.id())));
				yield live;
			}
		};
	}

	private ChildData container() {
		String id = identifier();
		if (accept('(')) {
			List<ChildData> children = new ArrayList<>();
			if (!accept(')')) {
				do {
					children.add(container());
				} while (accept(','));
				expect(')');
			}
			return new BranchData(id, null, null, children, null, null, null, Attributes.empty());
		}
		expect('[');
		List<DockableData> dockables = new ArrayList<>();
		if (!accept(']')) {
			do {
				dockables.add(new DockableData(identifier(), null, null, null, null, null, Attributes.empty()));
			} while (accept(','));
			expect(']');
		}
		return new LeafData(id, null, null, null, null, null, dockables, null, null, null, Attributes.empty());
	}

	private String identifier() {
		int start = position;
		while (position < text.length() && "()[],;".indexOf(text.charAt(position)) < 0)
			position++;
		if (start == position)
			throw new IllegalArgumentException("Expected an identifier at " + position + " in " + text);
		return text.substring(start, position);
	}

	private boolean accept(char c) {
		if (position < text.length() && text.charAt(position) == c) {
			position++;
			return true;
		}
		return false;
	}

	private void expect(char c) {
		if (!accept(c))
			throw new IllegalArgumentException("Expected '" + c + "' at " + position + " in " + text);
	}

	private void end() {
		if (position != text.length())
			throw new IllegalArgumentException("Unexpected text at " + position + " in " + text);
	}

	/**
	 * @param text
	 * 		Text of the layout.
	 *
	 * @return An editor of the snapshot of the text, for giving items of it state.
	 */
	public static Edit edit(String text) {
		return new Edit(snapshot(text));
	}

	/**
	 * Gives items of a snapshot state, by identifier. Roots are branches.
	 */
	public static final class Edit {
		private final LayoutSnapshot snapshot;
		private final Map<String, UnaryOperator<BranchData>> branches = new HashMap<>();
		private final Map<String, UnaryOperator<LeafData>> leaves = new HashMap<>();
		private final Map<String, UnaryOperator<DockableData>> dockables = new HashMap<>();

		private Edit(LayoutSnapshot snapshot) {
			this.snapshot = snapshot;
		}

		/**
		 * @param id
		 * 		Identifier of a branch or root.
		 * @param edit
		 * 		Change to make to its data.
		 *
		 * @return Self.
		 */
		public Edit branch(String id, UnaryOperator<BranchData> edit) {
			branches.put(id, edit);
			return this;
		}

		/**
		 * @param id
		 * 		Identifier of a leaf.
		 * @param edit
		 * 		Change to make to its data.
		 *
		 * @return Self.
		 */
		public Edit leaf(String id, UnaryOperator<LeafData> edit) {
			leaves.put(id, edit);
			return this;
		}

		/**
		 * @param id
		 * 		Identifier of a dockable.
		 * @param edit
		 * 		Change to make to its data.
		 *
		 * @return Self.
		 */
		public Edit dockable(String id, UnaryOperator<DockableData> edit) {
			dockables.put(id, edit);
			return this;
		}

		/**
		 * @return The snapshot with the edits made.
		 */
		public LayoutSnapshot get() {
			List<RootData> roots = snapshot.roots().stream()
					.map(root -> new RootData(branch(root.branch()), root.window())).toList();
			return new LayoutSnapshot(snapshot.version(), roots);
		}

		private BranchData branch(BranchData branch) {
			BranchData edited = branches.getOrDefault(branch.id(), UnaryOperator.identity()).apply(branch);
			List<ChildData> children = edited.children().stream().map(child -> switch (child) {
				case BranchData b -> (ChildData) branch(b);
				case LeafData l -> leaf(l);
			}).toList();
			return new BranchData(edited.id(), edited.orientation(), edited.dividerPositions(), children,
					edited.pruneWhenEmpty(), edited.resizableWithParent(), edited.sizePx(), edited.attributes());
		}

		private LeafData leaf(LeafData leaf) {
			LeafData edited = leaves.getOrDefault(leaf.id(), UnaryOperator.identity()).apply(leaf);
			List<DockableData> dockableData = edited.dockables().stream()
					.map(d -> dockables.getOrDefault(d.id(), UnaryOperator.identity()).apply(d)).toList();
			return new LeafData(edited.id(), edited.side(), edited.collapsed(), edited.uncollapsedSize(), edited.selected(),
					edited.canSplit(), dockableData, edited.pruneWhenEmpty(), edited.resizableWithParent(),
					edited.sizePx(), edited.attributes());
		}
	}
}
