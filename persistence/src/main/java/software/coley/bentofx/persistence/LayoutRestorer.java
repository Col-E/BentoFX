package software.coley.bentofx.persistence;

import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Bento;
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.control.DragDropStage;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.event.DockEvent;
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
import software.coley.bentofx.persistence.model.WindowData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Applies a {@link LayoutSnapshot} to a live {@link Bento} instance.
 *
 * @author Matt Coley
 */
final class LayoutRestorer {
	private static final double DEFAULT_WINDOW_WIDTH = 800;
	private static final double DEFAULT_WINDOW_HEIGHT = 600;
	private final Bento bento;
	private final DockBuilding builder;
	private final PersistenceHooks hooks;
	private final WindowStates windows;
	private final Supplier<@Nullable Scene> ownerSupplier;
	private final LiveIndex index;
	private final List<DockContainerRootBranch> liveRoots;

	// What the saved layout has, found by identity, so that what the live layout has beyond that can be removed.
	private final Set<DockContainer> keptContainers = new HashSet<>();
	private final Set<Dockable> keptDockables = new HashSet<>();
	private final List<String> created = new ArrayList<>();
	private final List<String> reused = new ArrayList<>();
	private final List<String> resolved = new ArrayList<>();
	private final List<String> bare = new ArrayList<>();
	private final List<String> removed = new ArrayList<>();
	private final List<String> warnings = new ArrayList<>();

	// Windows made for roots that were not live. They are shown last, once everything else is done, so they appear
	// as they are meant to be. If the load fails before that, they are never shown, and should not stay registered.
	private final List<DragDropStage> pendingWindows = new ArrayList<>();
	private boolean ownerResolved;
	private @Nullable Scene owner;

	// Anything to do with sizes and collapsing can only be done once everything is where the saved layout has it,
	// as a branch has its dividers and sizes set for the children it will have, so these are applied last.
	private final List<DividerState> dividers = new ArrayList<>();
	private final List<SizeState> sizes = new ArrayList<>();
	private final List<CollapseState> collapses = new ArrayList<>();

	private LayoutRestorer(Bento bento, PersistenceHooks hooks, WindowStates windows,
	                       Supplier<@Nullable Scene> ownerSupplier, LiveIndex index) {
		this.bento = bento;
		this.builder = bento.dockBuilding();
		this.hooks = hooks;
		this.windows = windows;
		this.ownerSupplier = ownerSupplier;
		this.index = index;
		this.liveRoots = List.copyOf(bento.getRootContainers());
	}

	/**
	 * Makes the live layout match the snapshot. Dockables and containers the live layout has are reused, and
	 * ones it does not have are made. Dockables and containers the snapshot does not have are removed:
	 * <ul>
	 *     <li>Dockables are {@link DockContainer#forceCloseDockable(Dockable) force closed}, which runs their close
	 *     listeners and fires {@link DockEvent.DockableClosing}, but cannot be stopped by either.</li>
	 *     <li>Containers are taken out of their parent, whether or not they would be pruned.</li>
	 *     <li>Roots in a {@link DragDropStage} are closed with their window.
	 *     Any other root is emptied, and keeps its window and its registration.</li>
	 * </ul>
	 * A saved root that is not live is made, with a window. A saved root that is live, which includes windows made by
	 * an earlier load, is reused. The state of the window is applied to the window of every root that has one,
	 * and a window that is made is shown last.
	 * <p>
	 * The restoration is bracketed by {@link DockEvent.LayoutRestoring} and {@link DockEvent.LayoutRestored}.
	 * Neither is fired when the load is refused before anything is changed, because the live layout uses an
	 * identifier more than once. Once {@code LayoutRestoring} is fired {@code LayoutRestored} is always fired too,
	 * after pruning is done, even if the restoration fails.
	 * <p>
	 * {@code LayoutRestored} means the model is restored, not that the layout has settled. Sizes
	 * that can only be set once the layout is computed may still be waiting for it when the event is fired.
	 * <p>
	 * There is no rollback. When restoration fails part way, the layout is left as it was at that point.
	 *
	 * @param bento
	 * 		Instance to change the layout of.
	 * @param snapshot
	 * 		Layout snapshot to restore.
	 * @param hooks
	 * 		Hooks to let the application supply dockables.
	 * @param windows
	 * 		Applies the saved state of windows.
	 * @param ownerSupplier
	 * 		Gives the scene of the window that owns the windows made for roots that were not live.
	 * 		If it gives {@code null}, or a scene that is not in a stage, those have no owner, and a warning is added.
	 *
	 * @return What was done.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the live layout uses an identifier more than once, which is found before anything is changed,
	 * 		or a hook does not do what is asked of it, which leaves the layout part way restored.
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 */
	public static LoadResult restore(Bento bento, LayoutSnapshot snapshot, PersistenceHooks hooks,
	                                 WindowStates windows, Supplier<@Nullable Scene> ownerSupplier) throws LayoutPersistenceException {
		if (!Platform.isFxApplicationThread())
			throw new IllegalStateException("The layout must be restored on the JavaFX application thread");

		// Finding duplicate identifiers can refuse the load, so it comes before anything is fired or changed.
		LayoutRestorer restorer = new LayoutRestorer(bento, hooks, windows, ownerSupplier, LiveIndex.of(bento.getRootContainers(), "restored"));
		bento.events().fire(new DockEvent.LayoutRestoring());
		try {
			// While restoring we don't want temporary moving of dockables to trigger pruning.
			bento.suspendPruning(() -> {
				try {
					restorer.restoreRoots(snapshot);
					restorer.removeOmitted();
					restorer.applyLayoutState();
					restorer.showWindows();
				} catch (LayoutPersistenceException e) {
					throw new Failure(e);
				} finally {
					restorer.discardWindows();
				}
			});
		} catch (Failure failure) {
			throw failure.failure;
		} finally {
			// Pruning has ended by now, so listeners see the final layout.
			bento.events().fire(new DockEvent.LayoutRestored());
		}
		return new LoadResult(restorer.created, restorer.reused, restorer.resolved, restorer.bare, restorer.removed, restorer.warnings);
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
		for (RootData saved : snapshot.roots()) {
			// A live root is the application's window, or one made by an earlier load.
			boolean isNew = !(index.container(saved.id()) instanceof DockContainerRootBranch);
			DockContainerRootBranch root;
			if (isNew) {
				warnIfNotReusable(saved.id(), "a root");
				created.add(saved.id());
				root = builder.root(saved.id());
			} else {
				root = (DockContainerRootBranch) index.container(saved.id());
			}
			keptContainers.add(root);

			applyBranch(root, saved.branch());
			placeChildren(root, saved.branch().children());

			RootData data = hook("the root", saved.id(), () -> hooks.beforeApply(root, saved));
			if (isNew)
				createWindow(root, data.window());
			else if (data.window() != null)
				applyWindow(root, data.window());
		}
	}

	/**
	 * Gives a root made for the load a window, which is not shown until the end of the load.
	 *
	 * @param root
	 * 		Root to put in a window.
	 * @param saved
	 * 		Saved state of the window, or {@code null} if there is none to apply.
	 */
	private void createWindow(DockContainerRootBranch root, @Nullable WindowData saved) {
		Rectangle2D bounds = saved == null ?
				new Rectangle2D(0, 0, DEFAULT_WINDOW_WIDTH, DEFAULT_WINDOW_HEIGHT) :
				new Rectangle2D(saved.x(), saved.y(), saved.width(), saved.height());

		// The root is registered once it has a scene, so from here on it has to be shown or discarded.
		DragDropStage stage = bento.stageBuilding().newStageForRoot(ownerScene(), root, bounds);
		pendingWindows.add(stage);
		if (saved != null)
			windows.apply(stage, saved);
	}

	/**
	 * Applies saved window state to the window a live root is in.
	 *
	 * @param root
	 * 		Live root.
	 * @param saved
	 * 		Saved state of the window.
	 */
	private void applyWindow(DockContainerRootBranch root, WindowData saved) {
		Scene scene = root.getScene();
		if (scene != null && scene.getWindow() != null)
			windows.apply(scene.getWindow(), saved);
	}

	/**
	 * @return The scene of the window that owns the windows made by the load, if it has one.
	 */
	private @Nullable Scene ownerScene() {
		if (!ownerResolved) {
			ownerResolved = true;
			Scene scene = ownerSupplier.get();
			if (scene != null && scene.getWindow() instanceof Stage)
				owner = scene;
			else
				warnings.add("There is no window to own the windows made for the saved roots, so they have no owner");
		}
		return owner;
	}

	/**
	 * Shows the windows made for roots that were not live.
	 */
	private void showWindows() {
		while (!pendingWindows.isEmpty())
			pendingWindows.removeFirst().show();
	}

	/**
	 * Gets rid of the windows made for the load that were not shown, which is only the case if it failed.
	 * A root is registered as soon as it is in a scene, and does not stop being so by the window being hidden,
	 * but it does when the scene has no root, as {@link DragDropStage} does when hiding.
	 */
	private void discardWindows() {
		for (DragDropStage stage : pendingWindows)
			stage.getScene().setRoot(new Region());
		pendingWindows.clear();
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
			keptContainers.add(container);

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

		warnIfNotReusable(id, describe(data));
		created.add(id);
		return data instanceof BranchData ? builder.branch(id) : builder.leaf(id);
	}

	/**
	 * Adds a warning if the live layout has something with the identifier, as it is then not what the saved layout has.
	 *
	 * @param id
	 * 		Identifier of the saved container.
	 * @param saved
	 * 		Description of what the saved container is.
	 */
	private void warnIfNotReusable(String id, String saved) {
		DockContainer live = index.container(id);
		if (live != null)
			warnings.add("'" + id + "' is " + describe(live) + " in the live layout, but " + saved
					+ " in the saved one, so a new one is made");
		else if (index.dockable(id) != null)
			warnings.add("'" + id + "' is a dockable in the live layout, but " + saved
					+ " in the saved one, so a new one is made");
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
			keptDockables.add(dockable);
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
	 * Removes what the live layout has and the saved layout does not. This is done once everything the saved layout
	 * has is in place, so nothing it wants is removed with a container that is not wanted, and before sizes are
	 * applied, so they are set for the children that will remain.
	 * <p>
	 * Nothing here relies on pruning, as that can be turned off for a container.
	 */
	private void removeOmitted() {
		// Close dockables first, so any listeners see the layout before containers are taken apart.
		for (Dockable dockable : index.dockables()) {
			// A close listener can have moved or closed others, so check where it is now.
			DockContainerLeaf leaf = dockable.getContainer();
			if (leaf != null && !keptDockables.contains(dockable) && leaf.forceCloseDockable(dockable))
				removed.add(dockable.getIdentifier());
		}

		for (DockContainerRootBranch root : liveRoots) {
			if (keptContainers.contains(root))
				removeChildren(root, false);
			else
				removeRoot(root);
		}
	}

	/**
	 * Removes a root the saved layout does not have.
	 * If it is in a window the library made the window is closed, otherwise the root is emptied, as the
	 * window belongs to the application.
	 *
	 * @param root
	 * 		Root to remove.
	 */
	private void removeRoot(DockContainerRootBranch root) {
		Scene scene = root.getScene();
		if (scene != null && scene.getWindow() instanceof DragDropStage stage) {
			// Closing it directly is not stopped by dockables that cannot be closed, as a close request is.
			collectIds(root, removed);
			stage.close();
		} else {
			removeChildren(root, true);
		}
	}

	/**
	 * @param branch
	 * 		Branch to remove children of.
	 * @param all
	 *        {@code true} to remove all children. {@code false} to remove only the ones the saved layout does not have,
	 * 		and do the same within the ones it does.
	 */
	private void removeChildren(DockContainerBranch branch, boolean all) {
		for (DockContainer child : List.copyOf(branch.getChildContainers())) {
			if (all || !keptContainers.contains(child)) {
				List<String> ids = new ArrayList<>();
				collectIds(child, ids);
				if (branch.removeContainer(child))
					removed.addAll(ids);
			} else if (child instanceof DockContainerBranch childBranch) {
				removeChildren(childBranch, false);
			}
		}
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
		for (DividerState state : dividers) {
			double[] positions = state.positions.stream().mapToDouble(Double::doubleValue).toArray();

			// Workaround for JavaFX SplitPaneSkin divider positioning bug.
			//
			// - SplitPane children update, the old content wrapper + dividers are replaced with new ones.
			//   - But the content wrappers start with an area of 0, and the cached 'previousSize' isn't reset.
			// - If the SplitPane size changes before it is laid out, the content is resized 'incrementally'.
			//   - But because the 'previousSize' is wrong, and the new content isn't laid out, we obviously
			//     don't get the correct sizes for the new content wrappers, and the dividers are positioned incorrectly.
			//
			// Every position is set to something else first so each of them is a proper change.
			//
 			// Related bugs:
			// - JDK-8088118: SplitPane setDividerPositions does not update the positions correctly
			// - JDK-8095894: SplitPane Divider Position Inconsistent Behaviour
			// - JDK-8092863: SplitPane does not remember divider positions
			double[] changed = new double[positions.length];
			for (int i = 0; i < positions.length; i++)
				changed[i] = positions[i] > 0.5 ? positions[i] - 0.1 : positions[i] + 0.1;
			state.branch.setDividerPositions(changed);
			state.branch.setDividerPositions(positions);
		}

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
	 * 		Container to get the identifier of, and those of everything in it.
	 * @param ids
	 * 		List to add the identifiers to.
	 */
	private static void collectIds(DockContainer container, List<String> ids) {
		ids.add(container.getIdentifier());
		if (container instanceof DockContainerBranch branch)
			branch.getChildContainers().forEach(child -> collectIds(child, ids));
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
