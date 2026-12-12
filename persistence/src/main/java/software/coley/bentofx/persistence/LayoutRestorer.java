package software.coley.bentofx.persistence;

import javafx.application.Platform;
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
			if (index.container(root.id()) instanceof DockContainerRootBranch live)
				placeChildren(live, root.branch().children());
			else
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
				case BranchData branch -> placeChildren((DockContainerBranch) container, branch.children());
				case LeafData leaf -> placeDockables((DockContainerLeaf) container, leaf.dockables());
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
		for (int i = 0; i < saved.size(); i++)
			placeDockable(leaf, i, dockable(saved.get(i)));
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
