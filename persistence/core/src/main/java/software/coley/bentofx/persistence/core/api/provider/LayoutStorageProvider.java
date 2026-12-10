package software.coley.bentofx.persistence.core.api.provider;

import software.coley.bentofx.persistence.core.api.storage.LayoutStorage;

import java.util.List;

/**
 * Supplies the {@link LayoutStorage} that decides where a docking layout is
 * written to, and lists and removes the layouts its destination holds.
 *
 * <p><b>Layouts must be kept per codec.</b> A stored layout is identified by
 * its layout identifier together with the identifier of the codec that wrote
 * it. A layout written by one codec must not be listed, opened, or removed
 * using another codec's identifier, even when both are kept in the same
 * destination.</p>
 *
 * @author Phil Bryant
 */
public interface LayoutStorageProvider extends Candidate {

	/**
	 * {@return a new {@link LayoutStorage} for reading and writing the layout
	 * with the specified identifier, as written by the specified codec.}
	 *
	 * <p>Closing a returned {@link LayoutStorage} must not affect any other
	 * {@link LayoutStorage} this provider has returned, even one for the same
	 * arguments. Closing it is the caller's responsibility.</p>
	 *
	 * @param layoutIdentifier identifies the layout.
	 * @param codecIdentifier identifies the codec whose output is stored.
	 */
	LayoutStorage getLayoutStorage(
			final String layoutIdentifier,
			final String codecIdentifier
	);

	/**
	 * {@return the identifiers of the layouts this destination holds that were
	 * written by the specified codec, in no particular order. Empty when it
	 * holds none.}
	 *
	 * <p>An entry with no content is not a layout and should not be listed.
	 * Layouts written by other codecs must not be listed either.</p>
	 *
	 * <p>When the destination cannot be reached, the implementation must throw
	 * an unchecked exception rather than return an empty list.</p>
	 *
	 * @param codecIdentifier identifies the codec whose layouts are listed.
	 */
	List<String> getLayoutIdentifiers(final String codecIdentifier);

	/**
	 * {@return {@code true} when this destination holds a layout for the
	 * specified identifiers, otherwise {@code false}.}
	 *
	 * <p>The result must match what {@link LayoutStorage#exists()} returns for
	 * the layout's {@link LayoutStorage}. An implementation may override this
	 * method to answer without opening one.</p>
	 *
	 * @param layoutIdentifier identifies the layout.
	 * @param codecIdentifier identifies the codec whose output is stored.
	 */
	default boolean isLayoutStored(
			final String layoutIdentifier,
			final String codecIdentifier
	) {
		try (final LayoutStorage layoutStorage =
					 getLayoutStorage(layoutIdentifier, codecIdentifier)) {
			return layoutStorage.exists();
		}
	}

	/**
	 * Removes the layout stored for the specified identifiers, if there is one.
	 *
	 * <p>The implementation must not require
	 * {@link #getLayoutStorage(String, String)} to have been called first.</p>
	 *
	 * @param layoutIdentifier identifies the layout to remove.
	 * @param codecIdentifier identifies the codec whose output is stored.
	 *
	 * @return {@code true} when a layout was removed, {@code false} when there
	 * was nothing to remove.
	 */
	boolean deleteLayout(
			final String layoutIdentifier,
			final String codecIdentifier
	);
}
