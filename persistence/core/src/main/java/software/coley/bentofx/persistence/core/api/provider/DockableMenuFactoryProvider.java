package software.coley.bentofx.persistence.core.api.provider;

import software.coley.bentofx.dockable.DockableMenuFactory;

import java.util.Optional;

/**
 * Resolves {@link DockableMenuFactory} instances by identifier.
 *
 * <p>Nothing in the persistence framework requires an implementation. It is
 * offered for applications to implement so a menu factory can be attached to a
 * {@code Dockable} when it is restored.</p>
 *
 * <p>Because restored dockables take their context menus from the factory
 * provided to the {@code DockableContent}, an application is free to set that
 * factory directly rather than implementing this interface.</p>
 *
 * @author Phil Bryant
 */
public interface DockableMenuFactoryProvider {

	/**
	 * {@return an {@code Optional<DockableMenuFactory>} for the given identifier.}
	 * Implementations should return an empty {@code Optional} when no
	 * {@link DockableMenuFactory} is available for the identifier.
	 *
	 * @param identifier the identifier of the {@link DockableMenuFactory}
	 * to be returned.
	 */
	Optional<DockableMenuFactory> getDockableMenuFactory(String identifier);
}
