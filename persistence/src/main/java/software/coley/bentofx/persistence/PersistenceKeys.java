package software.coley.bentofx.persistence;

import software.coley.bentofx.dockable.Dockable;

/**
 * Keys of the values this library puts in {@link Dockable#getProperties()}.
 *
 * @author Matt Coley
 */
public final class PersistenceKeys {
	/** @see #isBare(Dockable) */
	public static final String BARE_DOCKABLE = "software.coley.bentofx.persistence.bare";

	private PersistenceKeys() {}

	/**
	 * @param dockable
	 * 		Some dockable.
	 *
	 * @return {@code true} when the dockable is a bare placeholder.
	 */
	public static boolean isBare(Dockable dockable) {
		return dockable.hasProperties() && Boolean.TRUE.equals(dockable.getProperties().get(BARE_DOCKABLE));
	}
}
