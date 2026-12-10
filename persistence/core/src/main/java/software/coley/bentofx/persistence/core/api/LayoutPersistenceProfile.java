package software.coley.bentofx.persistence.core.api;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.persistence.core.api.storage.LayoutIdentifiers;

import java.util.Objects;
import java.util.Optional;

/**
 * Identifies the docking layout to save or restore and, optionally, the codec
 * and storage provider implementations to use and the human-readable name to
 * store with it.
 *
 * <p>When the codec or storage identifier is {@code null}, the persistence
 * provider selects one.</p>
 *
 * @param layoutIdentifier stable identifier for the saved layout
 * @param codecIdentifier optional codec provider identifier
 * @param storageIdentifier optional storage provider identifier
 * @param displayName optional human-readable name stored with the layout
 * @param group optional group the layout belongs to, {@code null} when it
 * belongs to none
 * @author Phil Bryant
 */
public record LayoutPersistenceProfile(
		String layoutIdentifier,
		@Nullable String codecIdentifier,
		@Nullable String storageIdentifier,
		@Nullable String displayName,
		@Nullable String group
) {

	/**
	 * Canonical constructor.
	 *
	 * <p>The layout identifier must satisfy
	 * {@link LayoutIdentifiers#requireValid(String)}. The codec and storage
	 * identifiers may be {@code null} but must not be blank. The display name
	 * and group are not checked.</p>
	 *
	 * @throws NullPointerException if the layout identifier is {@code null}.
	 * @throws IllegalArgumentException if the layout identifier is not usable,
	 * or the codec or storage identifier is blank.
	 */
	public LayoutPersistenceProfile {
		LayoutIdentifiers.requireValid(layoutIdentifier);
		requireNullOrNonBlank(codecIdentifier, "codecIdentifier");
		requireNullOrNonBlank(storageIdentifier, "storageIdentifier");
	}

	/**
	 * Create a profile with explicit codec and storage selection and no display
	 * name.
	 *
	 * @param layoutIdentifier stable identifier for the saved layout
	 * @param codecIdentifier codec provider identifier
	 * @param storageIdentifier storage provider identifier
	 */
	public LayoutPersistenceProfile(
			final String layoutIdentifier,
			final @Nullable String codecIdentifier,
			final @Nullable String storageIdentifier
	) {
		this(layoutIdentifier, codecIdentifier, storageIdentifier, null, null);
	}

	/**
	 * Create a profile carrying a display name but no group.
	 *
	 * @param layoutIdentifier stable identifier for the saved layout
	 * @param codecIdentifier optional codec provider identifier
	 * @param storageIdentifier optional storage provider identifier
	 * @param displayName optional human-readable name stored with the layout
	 */
	public LayoutPersistenceProfile(
			final String layoutIdentifier,
			final @Nullable String codecIdentifier,
			final @Nullable String storageIdentifier,
			final @Nullable String displayName
	) {
		this(
				layoutIdentifier,
				codecIdentifier,
				storageIdentifier,
				displayName,
				null
		);
	}

	/**
	 * Create a profile with no codec, storage, display name or group.
	 *
	 * @param layoutIdentifier stable identifier for the saved layout
	 * @return layout persistence profile
	 */
	public static LayoutPersistenceProfile getLayoutPersistenceProfile(final String layoutIdentifier) {
		return new LayoutPersistenceProfile(
				layoutIdentifier,
				null,
				null,
				null,
				null
		);
	}

	/**
	 * Create a profile that carries a display name to store with the layout.
	 *
	 * <p>The layout identifier is not derived from the display name.</p>
	 *
	 * @param layoutIdentifier stable identifier for the saved layout
	 * @param displayName human-readable name to store with the layout
	 * @param codecIdentifier optional codec provider identifier
	 * @param storageIdentifier optional storage provider identifier
	 * @return layout persistence profile
	 */
	public static LayoutPersistenceProfile named(
			final String layoutIdentifier,
			final String displayName,
			final @Nullable String codecIdentifier,
			final @Nullable String storageIdentifier
	) {
		Objects.requireNonNull(displayName, "displayName");

		return new LayoutPersistenceProfile(
				layoutIdentifier,
				codecIdentifier,
				storageIdentifier,
				displayName,
				null
		);
	}

	/**
	 * {@return this profile with a different display name and group, and the
	 * same selections otherwise.}
	 *
	 * <p>A {@code null} value means no display name or no group, not the
	 * current one.</p>
	 *
	 * @param displayName the name to store, or {@code null} to store none.
	 * @param group the group to store, or {@code null} for no group.
	 */
	public LayoutPersistenceProfile withNaming(
			final @Nullable String displayName,
			final @Nullable String group
	) {
		return new LayoutPersistenceProfile(
				layoutIdentifier,
				codecIdentifier,
				storageIdentifier,
				displayName,
				group
		);
	}

	/**
	 * {@return this profile's display name, if it carries one.}
	 */
	public Optional<String> findDisplayName() {
		return Optional.ofNullable(displayName);
	}

	/**
	 * {@return the group this profile's layout belongs to, if it belongs to
	 * one.}
	 */
	public Optional<String> findGroup() {
		return Optional.ofNullable(group);
	}

	/**
	 * Rejects a blank value, accepts {@code null} or any non-blank value.
	 *
	 * @param value the value to check.
	 * @param parameterName the name of the field, for the exception message.
	 * @throws IllegalArgumentException if the value is non-null and blank.
	 */
	private static void requireNullOrNonBlank(
			final @Nullable String value,
			final String parameterName
	) {
		if (value != null && value.isBlank()) {
			throw new IllegalArgumentException(parameterName + " must not be blank.");
		}
	}
}
