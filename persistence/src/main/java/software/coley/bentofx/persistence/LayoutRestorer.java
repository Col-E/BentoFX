package software.coley.bentofx.persistence;

import javafx.application.Platform;
import javafx.scene.control.SplitPane;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Bento;
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.ChildData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.model.RootData;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Applies a {@link LayoutSnapshot} to a live {@link Bento} instance.
 *
 * @author Matt Coley
 */
public final class LayoutRestorer {
	private final DockBuilding builder;
	private final PersistenceHooks hooks;
	private final LiveIndex index;
	private final List<String> created = new ArrayList<>();
	private final List<String> reused = new ArrayList<>();
	private final List<String> resolved = new ArrayList<>();
	private final List<String> bare = new ArrayList<>();
	private final List<String> warnings = new ArrayList<>();

	// Anything to do with sizes and collapsing can only be done once everything is where the saved layout has it,
	// as a branch has its dividers and sizes set for the children it will have, so these are applied last.
	private final List<DividerState> dividers = new ArrayList<>();
	private final List<SizeState> sizes = new ArrayList<>();
	private final List<CollapseState> collapses = new ArrayList<>();

	private LayoutRestorer(Bento bento, PersistenceHooks hooks, LiveIndex index) {
		this.builder = bento.dockBuilding();
		this.hooks = hooks;
		this.index = index;
	}

	/**
	 * @param bento
	 * 		Instance to change the layout of.
	 * @param snapshot
	 * 		Layout snapshot to restore.
	 * @param hooks
	 * 		Hooks to let the application supply dockables.
	 *
	 * @return What was done.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the live layout uses an identifier more than once, which is found before anything is changed,
	 * 		or a hook does not do what is asked of it, which leaves the layout part way restored.
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 */
	public static LoadResult restore(Bento bento, LayoutSnapshot snapshot, PersistenceHooks hooks) throws LayoutPersistenceException {
		if (!Platform.isFxApplicationThread())
			throw new IllegalStateException("The layout must be restored on the JavaFX application thread");

		LayoutRestorer restorer = new LayoutRestorer(bento, hooks, LiveIndex.of(bento.getRootContainers(), "restored"));
		try {
			// While restoring we don't want temporary moving of dockables to trigger pruning.
			bento.suspendPruning(() -> {
				try {
					restorer.restoreRoots(snapshot);
					restorer.applyLayoutState();
				} catch (LayoutPersistenceException e) {
					throw new Failure(e);
				}
			});
		} catch (Failure failure) {
			throw failure.failure;
		}
		return new LoadResult(restorer.created, restorer.reused, restorer.resolved, restorer.bare, restorer.warnings);
	}

	/**
	 * Restores the roots of the snapshot into the live layout.
	 *
	 * @param snapshot
	 * 		Snapshot to restore.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private void restoreRoots(LayoutSnapshot snapshot) throws LayoutPersistenceException {
		for (RootData root : snapshot.roots()) {
			if (index.container(root.id()) instanceof DockContainerRootBranch live) {
				applyBranch(live, root.branch());
				placeChildren(live, root.branch().children());
			} else
				warnings.add("The root '" + root.id() + "' is not in the live layout, so it is skipped");
		}
	}

	/**
	 * Places the children of the saved parent into the live parent.
	 *
	 * @param parent
	 * 		Live parent to put children in.
	 * @param saved
	 * 		Saved children to place.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private void placeChildren(DockContainerBranch parent, List<ChildData> saved) throws LayoutPersistenceException {
		for (int i = 0; i < saved.size(); i++) {
			ChildData data = saved.get(i);
			DockContainer container = container(data);
			placeContainer(parent, i, container);
			switch (data) {
				case BranchData branch -> {
					applyBranch((DockContainerBranch) container, branch);
					placeChildren((DockContainerBranch) container, branch.children());
				}
				case LeafData leaf -> {
					DockContainerLeaf live = (DockContainerLeaf) container;
					LeafData effective = applyLeaf(live, leaf);
					placeDockables(live, leaf.dockables());
					select(live, effective);
				}
			}
		}
	}

	/**
	 * @param data
	 * 		Saved child to get the live container for.
	 *
	 * @return The live container, or a new one if there is none, or the live one is the wrong kind.
	 */
	private DockContainer container(ChildData data) {
		String id = data.id();
		DockContainer live = index.container(id);
		if (data instanceof BranchData) {
			// A root can only be a root, it cannot be put inside another container.
			if (live instanceof DockContainerBranch branch && !(live instanceof DockContainerRootBranch))
				return branch;
		} else if (live instanceof DockContainerLeaf leaf) {
			return leaf;
		}

		if (live != null)
			warnings.add("'" + id + "' is " + describe(live) + " in the live layout, but " + describe(data)
					+ " in the saved one, so a new one is made");
		else if (index.dockable(id) != null)
			warnings.add("'" + id + "' is a dockable in the live layout, but " + describe(data)
					+ " in the saved one, so a new one is made");
		created.add(id);
		return data instanceof BranchData ? builder.branch(id) : builder.leaf(id);
	}

	/**
	 * Places the dockables of the saved leaf into the live leaf.
	 *
	 * @param leaf
	 * 		Live leaf to put dockables in.
	 * @param saved
	 * 		Saved dockables to place.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private void placeDockables(DockContainerLeaf leaf, List<DockableData> saved) throws LayoutPersistenceException {
		for (int i = 0; i < saved.size(); i++) {
			DockableData data = saved.get(i);
			Dockable dockable = dockable(data);
			placeDockable(leaf, i, dockable);
			applyDockable(dockable, data);
		}
	}

	/**
	 * @return The live dockable, or if there is none, what the application supplies, or if it supplies none, a bare dockable.
	 */
	private Dockable dockable(DockableData data) throws LayoutPersistenceException {
		String id = data.id();
		Dockable live = index.dockable(id);
		if (live != null) {
			reused.add(id);
			return live;
		}

		if (index.container(id) != null)
			warnings.add("'" + id + "' is " + describe(index.container(id)) + " in the live layout, but a dockable in the saved one");

		Dockable supplied;
		try {
			supplied = hooks.resolveDockable(id, data);
		} catch (RuntimeException e) {
			throw new LayoutPersistenceException("Resolving the dockable '" + id + "' failed in a hook: " + e, e);
		}
		if (supplied != null) {
			if (!id.equals(supplied.getIdentifier()))
				throw new LayoutPersistenceException("The hook was asked for the dockable '" + id
						+ "' and gave one with the identifier '" + supplied.getIdentifier() + "'");
			resolved.add(id);
			return supplied;
		}

		bare.add(id);
		return BareDockables.create(builder, data);
	}

	/**
	 * @param parent
	 * 		Parent to put the container in.
	 * @param index
	 * 		Index to put the container at.
	 * @param container
	 * 		Container to put in the parent.
	 */
	private static void placeContainer(DockContainerBranch parent, int index, DockContainer container) {
		List<DockContainer> children = parent.getChildContainers();
		if (index < children.size() && children.get(index) == container)
			return;

		// Adding does not move a container that is in the parent already, only one from somewhere else.
		if (children.contains(container))
			parent.removeContainer(container);
		if (!parent.addContainer(index, container))
			throw new IllegalStateException("Could not put '" + container.getIdentifier()
					+ "' at " + index + " in '" + parent.getIdentifier() + "'");
	}

	/**
	 * @param leaf
	 * 		Leaf to put the dockable in.
	 * @param index
	 * 		Index to put the dockable at.
	 * @param dockable
	 * 		Dockable to put in the leaf.
	 */
	private static void placeDockable(DockContainerLeaf leaf, int index, Dockable dockable) {
		List<Dockable> dockables = leaf.getDockables();
		if (index < dockables.size() && dockables.get(index) == dockable)
			return;

		// Adding does not move a dockable that is in the leaf already, only one from somewhere else.
		if (dockables.contains(dockable))
			leaf.removeDockable(dockable);
		if (!leaf.addDockable(index, dockable))
			throw new IllegalStateException("Could not put '" + dockable.getIdentifier() + "' at " + index
					+ " in '" + leaf.getIdentifier() + "'");
	}

	/**
	 * Applies the saved state of a branch, which can be a root.
	 *
	 * @param branch
	 * 		Live branch.
	 * @param saved
	 * 		Saved state of the branch.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private void applyBranch(DockContainerBranch branch, BranchData saved) throws LayoutPersistenceException {
		BranchData data = hook("the container", saved.id(), () -> hooks.beforeApply(branch, saved));
		if (data == null)
			return;

		if (data.orientation() != null)
			branch.setOrientation(data.orientation());
		if (data.pruneWhenEmpty() != null)
			branch.setPruneWhenEmpty(data.pruneWhenEmpty());

		// After the children are in, the branch can be resized with its parent, and its size along its parent can be set.
		applyChildState(branch, data.resizableWithParent(), data.sizePx());
		if (data.dividerPositions() != null)
			dividers.add(new DividerState(branch, data.dividerPositions()));
	}

	/**
	 * Applies the saved state of a leaf, except for the selected dockable, which is last once the dockables are in.
	 *
	 * @param leaf
	 * 		Live leaf.
	 * @param saved
	 * 		Saved state of the leaf.
	 *
	 * @return The state that was applied, which is what the hook gave. {@code null} if the hook said to apply none of it.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private @Nullable LeafData applyLeaf(DockContainerLeaf leaf, LeafData saved) throws LayoutPersistenceException {
		LeafData data = hook("the container", saved.id(), () -> hooks.beforeApply(leaf, saved));
		if (data == null)
			return null;

		// The side comes first, as collapsing is only possible for some sides.
		if (data.side() != null)
			leaf.setSide(data.side());
		if (data.canSplit() != null)
			leaf.setCanSplit(data.canSplit());
		if (data.pruneWhenEmpty() != null)
			leaf.setPruneWhenEmpty(data.pruneWhenEmpty());

		// After the dockables are in, the leaf can be resized with its parent, and its size along its parent can be set.
		applyChildState(leaf, data.resizableWithParent(), data.sizePx());
		if (data.uncollapsedSize() != null || data.collapsed() != null)
			collapses.add(new CollapseState(leaf, data.uncollapsedSize(), data.collapsed()));

		return data;
	}

	/**
	 * @param container
	 * 		A container in a branch. A root is not in one.
	 * @param resizableWithParent
	 * 		Whether the container is resized with its parent, {@code null} to leave as is.
	 * @param sizePx
	 * 		Size in pixels along its parent, {@code null} to leave as is.
	 */
	private void applyChildState(DockContainer container, @Nullable Boolean resizableWithParent, @Nullable Double sizePx) {
		if (resizableWithParent != null)
			SplitPane.setResizableWithParent(container.asRegion(), resizableWithParent);
		if (sizePx != null && container.getParentContainer() != null)
			sizes.add(new SizeState(container.getParentContainer(), container, sizePx));
	}

	/**
	 * Selects the dockable the leaf was saved with selected, once its dockables are in.
	 *
	 * @param leaf
	 * 		Live leaf.
	 * @param data
	 * 		The state that was applied to the leaf, or {@code null} if none was.
	 */
	private void select(DockContainerLeaf leaf, @Nullable LeafData data) {
		if (data == null || data.selected() == null)
			return;
		Dockable selected = leaf.getDockables().stream()
				.filter(d -> d.getIdentifier().equals(data.selected())).findFirst().orElse(null);
		if (selected == null)
			warnings.add("The leaf '" + leaf.getIdentifier() + "' was saved with '" + data.selected() + "' selected, which is not in it");
		else
			leaf.selectDockable(selected);
	}

	/**
	 * @param dockable
	 * 		Live dockable.
	 * @param saved
	 * 		Saved state of the dockable.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private void applyDockable(Dockable dockable, DockableData saved) throws LayoutPersistenceException {
		DockableData data = hook("the dockable", saved.id(), () -> hooks.beforeApply(dockable, saved));
		if (data == null)
			return;
		if (data.title() != null)
			dockable.setTitle(data.title());
		if (data.dragGroupMask() != null)
			dockable.setDragGroupMask(data.dragGroupMask());
		if (data.closable() != null)
			dockable.setClosable(data.closable());
		if (data.canBeDragged() != null)
			dockable.setCanBeDragged(data.canBeDragged());
		if (data.canBeDroppedToNewWindow() != null)
			dockable.setCanBeDroppedToNewWindow(data.canBeDroppedToNewWindow());
	}

	/**
	 * Applies remaining state that depends on the parent layout properties.
	 * <ul>
	 *     <li>Divider positions of branches.</li>
	 *     <li>Sizes of children that have one.</li>
	 *     <li>Collapsing of leaves.</li>
	 * </ul>
	 */
	private void applyLayoutState() {
		for (DividerState state : dividers)
			state.branch.setDividerPositions(state.positions.stream().mapToDouble(Double::doubleValue).toArray());

		for (SizeState state : sizes)
			state.parent.setContainerSizePx(state.child, state.px);

		for (CollapseState state : collapses) {
			DockContainerLeaf leaf = state.leaf;
			if (state.uncollapsedSize != null)
				leaf.setUncollapsedSize(state.uncollapsedSize);

			DockContainerBranch parent = leaf.getParentContainer();
			if (state.collapsed == null || state.collapsed == leaf.isCollapsed() || parent == null)
				continue;

			if (!parent.setContainerCollapsed(leaf, state.collapsed))
				warnings.add("The leaf '" + leaf.getIdentifier() + "' could not be " + (state.collapsed ? "collapsed" : "uncollapsed")
						+ ". It has to be the first or last in its parent, with its side suiting the orientation of the parent");
		}
	}

	/**
	 * Calls a hook, and if it throws, wraps the exception in a {@link LayoutPersistenceException} with a message
	 * that says what was being prepared.
	 *
	 * @param kind
	 * 		What is being prepared, for the message.
	 * @param id
	 * 		The identifier of what is being prepared, for the message.
	 * @param hook
	 * 		Hook to call.
	 *
	 * @return The result of the hook.
	 *
	 * @throws LayoutPersistenceException
	 * 		If the hook throws.
	 */
	private static <T> @Nullable T hook(String kind, String id, Supplier<@Nullable T> hook) throws LayoutPersistenceException {
		try {
			return hook.get();
		} catch (RuntimeException e) {
			throw new LayoutPersistenceException("Preparing " + kind + " '" + id + "' failed in a hook: " + e, e);
		}
	}

	/**
	 * @param container
	 * 		Container to describe.
	 *
	 * @return Generic description of the container.
	 */
	private static String describe(DockContainer container) {
		return switch (container) {
			case DockContainerRootBranch ignored -> "a root";
			case DockContainerBranch ignored -> "a branch";
			case DockContainerLeaf ignored -> "a leaf";
		};
	}

	/**
	 * @param data
	 * 		Saved child to describe.
	 *
	 * @return Generic description of the saved child.
	 */
	private static String describe(ChildData data) {
		return data instanceof BranchData ? "a branch" : "a leaf";
	}

	/**
	 * State of divider positions of a branch.
	 *
	 * @param branch
	 * 		The branch to apply the divider positions to.
	 * @param positions
	 * 		The divider positions to apply.
	 */
	private record DividerState(DockContainerBranch branch, List<Double> positions) {}

	/**
	 * State of a child that is resized with its parent, and its size along its parent.
	 *
	 * @param parent
	 * 		The branch holding the child.
	 * @param child
	 * 		The child to apply the state to.
	 * @param px
	 * 		Its size along its parent, or {@code null} when it is resized with its parent.
	 */
	private record SizeState(DockContainerBranch parent, DockContainer child, double px) {}

	/**
	 * State of a leaf that is collapsed or uncollapsed, and its uncollapsed size.
	 *
	 * @param leaf
	 * 		The leaf to apply the state to.
	 * @param uncollapsedSize
	 * 		Its uncollapsed size, or {@code null} to leave as is.
	 * @param collapsed
	 * 		Whether it is collapsed, or {@code null} to leave as is.
	 */
	private record CollapseState(DockContainerLeaf leaf, @Nullable Double uncollapsedSize,
	                             @Nullable Boolean collapsed) {}

	/**
	 * Exception used to bubble up a {@link LayoutPersistenceException} from a lambda.
	 */
	private static final class Failure extends RuntimeException {
		private final LayoutPersistenceException failure;

		private Failure(LayoutPersistenceException failure) {
			super(failure);
			this.failure = failure;
		}
	}
}
