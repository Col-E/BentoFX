package software.coley.bentofx.persistence.core.api.provider;

import software.coley.bentofx.layout.container.DockContainerLeafMenuFactory;

import java.util.Optional;


/**
 * Supplies the {@link DockContainerLeafMenuFactory} for a restored
 * {@code DockContainerLeaf}.
 *
 * @author Phil Bryant
 */
public interface DockContainerLeafMenuFactoryProvider {

	/**
	 * {@return an {@link Optional} containing the
	 * {@link DockContainerLeafMenuFactory} for the identifier, an empty
	 * {@code Optional} when no {@link DockContainerLeafMenuFactory} is
	 * available for the identifier.}
	 *
	 * @param dockContainerLeafIdentifier identifies the restored leaf.
	 */
	Optional<DockContainerLeafMenuFactory> getDockContainerLeafMenuFactory(
			final String dockContainerLeafIdentifier
	);
}
