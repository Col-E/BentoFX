package software.coley.bentofx.persistence.core.api;

import java.util.function.Supplier;

/**
 * Restores a stored docking layout.
 *
 * @author Phil Bryant
 */
public interface LayoutRestorer extends AutoCloseable {

	/**
	 * {@return {@code true} when the layout is stored, otherwise
	 * {@code false}.}
	 */
	boolean doesLayoutExist();

	/**
	 * {@return the stored {@link DockingLayout}, or the supplier's layout when
	 * the layout is not stored or cannot be restored.}
	 *
	 * <p>The returned layout's root branches are not attached to a
	 * {@code Scene}.</p>
	 *
	 * @param defaultLayoutSupplier supplies the layout to return when the
	 * layout is not stored or cannot be restored.
	 */
	DockingLayout restoreLayout(
			final Supplier<DockingLayout> defaultLayoutSupplier
	);

	@Override
	default void close() {
		// Default no-op. Implementations that own resources should override.
	}
}
