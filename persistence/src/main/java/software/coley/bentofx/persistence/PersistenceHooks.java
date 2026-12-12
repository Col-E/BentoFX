package software.coley.bentofx.persistence;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.DockableData;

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
	 * see {@link PersistenceKeys#BARE_DOCKABLE}.
	 */
	default @Nullable Dockable resolveDockable(String id, DockableData data) {
		return null;
	}
}
