package software.coley.bentofx.persistence.core.api.provider;

import software.coley.bentofx.persistence.core.api.DockingLayout;
import software.coley.bentofx.persistence.core.api.LayoutPersistenceProfile;

import java.util.function.Supplier;

/**
 * The owner of an application's docking layout, which can replace the layout
 * on screen with another.
 *
 * @author Phil Bryant
 */
public interface DockingLayoutOwner {

	/**
	 * {@return the layout the application builds for itself, without reading
	 * any stored layout.}
	 *
	 * <p>This method should only be called on the JavaFX Application
	 * Thread.</p>
	 */
	DockingLayout getDefaultDockingLayout();

	/**
	 * {@return the stored {@link DockingLayout}, or the supplier's layout when
	 * the layout is not stored or cannot be restored.}
	 *
	 * @param layoutPersistenceProfile identifies the layout to restore.
	 * @param fallbackLayoutSupplier supplies the layout to return when the
	 * layout is not stored or cannot be restored.
	 *
	 * @see #getDefaultDockingLayout()
	 */
	DockingLayout getDockingLayout(
			LayoutPersistenceProfile layoutPersistenceProfile,
			Supplier<DockingLayout> fallbackLayoutSupplier
	);

	/**
	 * Replaces the layout on screen with the supplied layout.
	 *
	 * <p>This method should only be called on the JavaFX Application
	 * Thread.</p>
	 *
	 * @param dockingLayoutSupplier supplies the layout to switch to.
	 *
	 * @return {@code true} when the supplied layout was applied, {@code false}
	 * when the layout on screen is unchanged.
	 */
	boolean switchToLayout(Supplier<DockingLayout> dockingLayoutSupplier);

	/**
	 * {@return the provider this application reads and writes layouts through.}
	 *
	 * <p>Each call should return the same instance.</p>
	 */
	DockingLayoutPersistenceProvider getDockingLayoutPersistenceProvider();

	/**
	 * {@return the provider of the {@code Bento}s whose layouts this
	 * application saves and restores.}
	 *
	 * <p>This should be the same provider the application passes to its own
	 * savers and restorers.</p>
	 */
	BentoProvider getBentoProvider();
}
