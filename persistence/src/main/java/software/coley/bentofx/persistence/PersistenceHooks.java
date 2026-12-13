package software.coley.bentofx.persistence;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.model.RootData;

/**
 * Hooks for the persistence system to allow applications to add their own data to the layout.
 *
 * @author Matt Coley
 */
public interface PersistenceHooks {
	/**
	 * Called when a container is saved, for every root, branch and leaf.
	 *
	 * @param container
	 * 		Live container being saved.
	 * @param out
	 * 		Builder for the {@link Attributes} saved with the container.
	 */
	default void saveContainer(DockContainer container, Attributes.Builder out) {}

	/**
	 * Called when a dockable is saved.
	 *
	 * @param dockable
	 * 		Live dockable being saved.
	 * @param out
	 * 		Builder for the {@link Attributes} saved with the dockable.
	 */
	default void saveDockable(Dockable dockable, Attributes.Builder out) {}

	/**
	 * Called when a layout is loaded that has a dockable which is not in the live layout.
	 * <p>
	 * This is where an application makes the dockable, with its content, icon and menus, none of which are saved.
	 *
	 * @param id
	 * 		Identifier of the dockable in the saved layout.
	 * @param data
	 * 		What was saved of the dockable.
	 *
	 * @return A dockable that has the identifier, which is put where the saved layout has it.
	 * {@code null} if the application cannot make it, which gives a placeholder dockable,
	 * see {@link PersistenceKeys#isBare(Dockable)}.
	 */
	default @Nullable Dockable resolveDockable(String id, DockableData data) {
		return null;
	}

	/**
	 * Called when a container is loaded that has saved state, just before that state is applied to it.
	 * It is called once, for containers that were made as well as those that were live, and before anything of that
	 * container's state has been applied.
	 *
	 * @param container
	 * 		Live container, which is already where the saved layout has it.
	 * @param data
	 * 		Saved state of the container.
	 *
	 * @return The state to apply. {@code null} to apply none of it, the container stays where it is.
	 */
	default @Nullable BranchData beforeApply(DockContainerBranch container, BranchData data) {
		return data;
	}

	/**
	 * Called when a leaf is loaded that has saved state, just before that state is applied to it.
	 *
	 * @param container
	 * 		Live leaf, which is already where the saved layout has it.
	 * @param data
	 * 		Saved state of the leaf.
	 *
	 * @return The state to apply. {@code null} to apply none of it, the leaf stays where it is.
	 */
	default @Nullable LeafData beforeApply(DockContainerLeaf container, LeafData data) {
		return data;
	}

	/**
	 * Called when a root is loaded that has saved state, just before that state is applied to it.
	 * The state of the root as a branch is passed to {@link #beforeApply(DockContainerBranch, BranchData)} instead.
	 * <p>
	 * Only the {@link RootData#window() window} of the result is used.
	 * Return {@code data.withWindow(null)} to leave the window of the root alone.
	 * A root that is not live is still given a window, but not one that has the saved state.
	 *
	 * @param container
	 * 		Live root, which has its saved structure. It may be one that was made for the load.
	 * @param data
	 * 		Saved state of the root.
	 *
	 * @return The data to take the window state from.
	 */
	default RootData beforeApply(DockContainerRootBranch container, RootData data) {
		return data;
	}

	/**
	 * Called when a dockable is loaded that has saved state, just before that state is applied to it.
	 *
	 * @param dockable
	 * 		Live dockable, which is already where the saved layout has it.
	 * @param data
	 * 		Saved state of the dockable.
	 *
	 * @return The state to apply. {@code null} to apply none of it, the dockable stays where it is.
	 */
	default @Nullable DockableData beforeApply(Dockable dockable, DockableData data) {
		return data;
	}
}
