package software.coley.bentofx.persistence;

import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.persistence.model.Attributes;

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
}
