package software.coley.bentofx.persistence.core.api.provider;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.persistence.core.api.BentoStateException;
import software.coley.bentofx.persistence.core.api.LayoutPersistenceProfile;
import software.coley.bentofx.persistence.core.api.LayoutRestorer;
import software.coley.bentofx.persistence.core.api.LayoutSaver;

import java.util.List;

import static software.coley.bentofx.persistence.core.api.LayoutPersistenceProfile.getLayoutPersistenceProfile;

/**
 * Creates the {@link LayoutSaver}s and {@link LayoutRestorer}s for docking
 * layouts, and reads and changes the layouts already stored.
 *
 * @author Phil Bryant
 */
public interface DockingLayoutPersistenceProvider {

	/**
	 * {@return a {@link LayoutSaver} for the layout with the specified
	 * identifier.}
	 *
	 * @param layoutIdentifier identifies the layout to save.
	 * @param bentoProvider supplies the {@code Bento}s whose layout is saved.
	 *
	 * @throws BentoStateException when the {@link LayoutSaver} cannot be
	 * created.
	 */
	default LayoutSaver getLayoutSaver(
			final String layoutIdentifier,
			final BentoProvider bentoProvider
	) throws BentoStateException {
		return getLayoutSaver(
				getLayoutPersistenceProfile(layoutIdentifier),
				bentoProvider
		);
	}

	/**
	 * {@return a {@link LayoutSaver} for the specified profile.}
	 *
	 * <p>The caller owns the returned {@link LayoutSaver} and should close it
	 * before the JavaFX toolkit shuts down, as {@link LayoutSaver#close()}
	 * describes.</p>
	 *
	 * @param layoutPersistenceProfile identifies the layout to save, and
	 * optionally the codec and storage to save it with.
	 * @param bentoProvider supplies the {@code Bento}s whose layout is saved.
	 *
	 * @throws BentoStateException when the {@link LayoutSaver} cannot be
	 * created.
	 */
	LayoutSaver getLayoutSaver(
			final LayoutPersistenceProfile layoutPersistenceProfile,
			final BentoProvider bentoProvider
	) throws BentoStateException;

	/**
	 * {@return a {@link LayoutRestorer} for the layout with the specified
	 * identifier.}
	 *
	 * @param layoutIdentifier identifies the layout to restore.
	 * @param bentoProvider supplies the {@code Bento}s to restore into.
	 * @param dockableContentProvider supplies the content of restored
	 * {@code Dockable}s.
	 * @param stageIconImageProvider supplies the icons of restored
	 * {@code DragDropStage}s, or {@code null} to leave their icons unset.
	 * @param dockContainerLeafMenuFactoryProvider supplies the menu factory of
	 * restored {@code DockContainerLeaf}s, or {@code null} to leave their menus
	 * unset.
	 *
	 * @throws BentoStateException when the {@link LayoutRestorer} cannot be
	 * created.
	 */
	default LayoutRestorer getLayoutRestorer(
			final String layoutIdentifier,
			final BentoProvider bentoProvider,
			final DockableContentProvider dockableContentProvider,
			final @Nullable StageIconImageProvider stageIconImageProvider,
			final @Nullable DockContainerLeafMenuFactoryProvider dockContainerLeafMenuFactoryProvider
	) throws BentoStateException {
		return getLayoutRestorer(
				getLayoutPersistenceProfile(layoutIdentifier),
				bentoProvider,
				dockableContentProvider,
				stageIconImageProvider,
				dockContainerLeafMenuFactoryProvider
		);
	}

	/**
	 * {@return a {@link LayoutRestorer} for the specified profile.}
	 *
	 * @param layoutPersistenceProfile identifies the layout to restore, and
	 * optionally the codec and storage holding it.
	 * @param bentoProvider supplies the {@code Bento}s to restore into.
	 * @param dockableContentProvider supplies the content of restored
	 * {@code Dockable}s.
	 * @param stageIconImageProvider supplies the icons of restored
	 * {@code DragDropStage}s, or {@code null} to leave their icons unset.
	 * @param dockContainerLeafMenuFactoryProvider supplies the menu factory of
	 * restored {@code DockContainerLeaf}s, or {@code null} to leave their menus
	 * unset.
	 *
	 * @throws BentoStateException when the {@link LayoutRestorer} cannot be
	 * created.
	 */
	LayoutRestorer getLayoutRestorer(
			final LayoutPersistenceProfile layoutPersistenceProfile,
			final BentoProvider bentoProvider,
			final DockableContentProvider dockableContentProvider,
			final @Nullable StageIconImageProvider stageIconImageProvider,
			final @Nullable DockContainerLeafMenuFactoryProvider dockContainerLeafMenuFactoryProvider
	) throws BentoStateException;

	/**
	 * Saves the current docking layout once, under the specified identifier.
	 *
	 * @param layoutIdentifier identifies the layout to write.
	 * @param bentoProvider supplies the {@code Bento}s whose layout is saved.
	 *
	 * @throws BentoStateException when the layout cannot be saved.
	 */
	default void saveLayout(
			final String layoutIdentifier,
			final BentoProvider bentoProvider
	) throws BentoStateException {
		saveLayout(
				getLayoutPersistenceProfile(layoutIdentifier),
				bentoProvider
		);
	}

	/**
	 * Saves the current docking layout once, for the specified profile.
	 *
	 * <p>Nothing is left running and no storage is held once the call
	 * returns.</p>
	 *
	 * <p>Capturing the layout requires the JavaFX Application Thread, so this
	 * method must be called while the JavaFX toolkit is running. Only root
	 * branches attached to a {@code Scene} are saved.</p>
	 *
	 * @param layoutPersistenceProfile identifies the layout to write, and
	 * optionally the codec and storage to write it with.
	 * @param bentoProvider supplies the {@code Bento}s whose layout is saved.
	 *
	 * @throws BentoStateException when the layout cannot be saved.
	 */
	void saveLayout(
			final LayoutPersistenceProfile layoutPersistenceProfile,
			final BentoProvider bentoProvider
	) throws BentoStateException;

	/**
	 * {@return the identifiers of every layout the profile's storage holds, in
	 * no particular order.}
	 *
	 * <p>The list includes layouts written by a {@link LayoutSaver}, such as the
	 * session layout. An empty list means the storage holds no layouts, or that
	 * it cannot enumerate them.</p>
	 *
	 * @param layoutPersistenceProfile selects the codec and storage to ask.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected.
	 */
	List<String> getStoredLayoutIdentifiers(
			final LayoutPersistenceProfile layoutPersistenceProfile
	) throws BentoStateException;

	/**
	 * {@return a profile for each layout the profile's storage holds, carrying
	 * its identifier, display name and group, in no particular order.}
	 *
	 * <p>The same layouts are listed as by {@link #getStoredLayoutIdentifiers}.
	 * Each stored layout is read and decoded to get its display name and
	 * group. A layout that cannot be read is listed with no display name and
	 * no group.</p>
	 *
	 * <p>Each returned profile carries the codec and storage identifiers of the
	 * profile passed in.</p>
	 *
	 * @param layoutPersistenceProfile selects the codec and storage to ask.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected.
	 */
	List<LayoutPersistenceProfile> getStoredLayouts(
			final LayoutPersistenceProfile layoutPersistenceProfile
	) throws BentoStateException;

	/**
	 * {@return {@code true} when the profile's layout is stored, otherwise
	 * {@code false}.}
	 *
	 * @param layoutPersistenceProfile identifies the layout, and optionally the
	 * codec and storage holding it.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected.
	 */
	boolean isLayoutStored(
			final LayoutPersistenceProfile layoutPersistenceProfile
	) throws BentoStateException;

	/**
	 * Removes the profile's stored layout, if there is one.
	 *
	 * @param layoutPersistenceProfile identifies the layout to remove, and
	 * optionally the codec and storage holding it.
	 *
	 * @return {@code true} when a layout was removed, {@code false} when there
	 * was nothing to remove.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected.
	 */
	boolean deleteLayout(
			final LayoutPersistenceProfile layoutPersistenceProfile
	) throws BentoStateException;

	/**
	 * Stores a different display name and group for a stored layout, leaving
	 * its docking state unchanged.
	 *
	 * @param layoutPersistenceProfile identifies the layout, and carries the
	 * display name and group to store.
	 *
	 * @return {@code true} when the layout was rewritten, {@code false} when
	 * nothing is stored under that identifier, in which case nothing is
	 * written.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected,
	 * or the layout cannot be read or written.
	 */
	boolean updateStoredLayoutNaming(
			final LayoutPersistenceProfile layoutPersistenceProfile
	) throws BentoStateException;
}
