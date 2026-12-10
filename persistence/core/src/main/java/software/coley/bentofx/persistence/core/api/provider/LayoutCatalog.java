package software.coley.bentofx.persistence.core.api.provider;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.persistence.core.api.BentoStateException;
import software.coley.bentofx.persistence.core.api.LayoutPersistenceProfile;
import software.coley.bentofx.persistence.core.api.state.BentoState;

import java.util.List;
import java.util.Optional;

/**
 * A {@link DockingLayoutPersistenceProvider} that also keeps a catalog of its
 * stored layouts, which is the groups they are filed in and which named layout
 * is active, and that can read a stored layout's state without restoring it.
 *
 * @author Phil Bryant
 */
public interface LayoutCatalog extends DockingLayoutPersistenceProvider {

	/**
	 * {@return the stored layout groups, in the order they were stored. Empty
	 * when no group has been stored or the storage cannot enumerate them.}
	 *
	 * @param layoutPersistenceProfile selects the codec and storage to ask. Its
	 * layout identifier is not used.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected,
	 * or the groups cannot be read.
	 */
	List<String> getStoredGroups(
			final LayoutPersistenceProfile layoutPersistenceProfile
	) throws BentoStateException;

	/**
	 * Replaces the stored layout groups with the specified groups.
	 *
	 * @param layoutPersistenceProfile selects the codec and storage to write to.
	 * Its layout identifier is not used.
	 * @param groups every group that exists.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected,
	 * or the groups cannot be written.
	 */
	void setStoredGroups(
			final LayoutPersistenceProfile layoutPersistenceProfile,
			final List<String> groups
	) throws BentoStateException;

	/**
	 * {@return the identifier last recorded with
	 * {@link #setActiveLayoutIdentifier}, or an empty {@link Optional} when no
	 * named layout is recorded as active.}
	 *
	 * @param layoutPersistenceProfile selects the codec and storage to ask. Its
	 * layout identifier is not used.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected,
	 * or the record cannot be read.
	 */
	Optional<String> getActiveLayoutIdentifier(
			final LayoutPersistenceProfile layoutPersistenceProfile
	) throws BentoStateException;

	/**
	 * Records which named layout is active, or clears the record.
	 *
	 * @param layoutPersistenceProfile selects the codec and storage to write to.
	 * Its layout identifier is not used.
	 * @param layoutIdentifier the identifier to record, or {@code null} when no
	 * named layout is active.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected,
	 * or the record cannot be written.
	 */
	void setActiveLayoutIdentifier(
			final LayoutPersistenceProfile layoutPersistenceProfile,
			final @Nullable String layoutIdentifier
	) throws BentoStateException;

	/**
	 * {@return the state stored for the layout, or an empty {@link Optional}
	 * when nothing is stored for it or this catalog cannot read state back.}
	 *
	 * <p>Reading the state should not restore the layout, so no containers,
	 * dockables or content are built.</p>
	 *
	 * @param layoutPersistenceProfile identifies the layout, and selects the
	 * codec and storage to read it from.
	 *
	 * @throws BentoStateException when the codec or storage cannot be selected,
	 * or the layout cannot be read.
	 */
	default Optional<List<BentoState>> getStoredBentoStates(
			final LayoutPersistenceProfile layoutPersistenceProfile
	) throws BentoStateException {
		return Optional.empty();
	}
}
