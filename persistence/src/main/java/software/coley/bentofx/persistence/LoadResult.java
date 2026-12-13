package software.coley.bentofx.persistence;

import java.util.Collections;
import java.util.List;

/**
 * What happened to the items of a layout that was loaded. These are identifiers, in the order they were met.
 * Problems with single items do not stop a load, so they are reported here.
 *
 * @param created
 * 		Containers that were not in the live layout, and were made.
 * @param reused
 * 		Dockables that were in the live layout, and were put where the saved layout has them.
 * @param resolved
 * 		Dockables that were not in the live layout, and were supplied by
 *        {@link PersistenceHooks#resolveDockable(String, software.coley.bentofx.persistence.model.DockableData)}.
 * @param bare
 * 		Dockables that were not in the live layout, and nothing supplied. They were made with placeholder content,
 * 		see {@link PersistenceKeys#BARE_DOCKABLE}.
 * @param removed
 * 		Dockables and containers that were in the live layout, which the saved layout does not have.
 * 		Dockables were closed, and containers were taken out of the layout. When a container is removed
 * 		with others inside it, their identifiers are listed too. A window that is closed lists its root.
 * @param warnings
 * 		Descriptions of anything that did not go as the saved layout says.
 *
 * @author Matt Coley
 */
public record LoadResult(List<String> created,
                         List<String> reused,
                         List<String> resolved,
                         List<String> bare,
                         List<String> removed,
                         List<String> warnings) {
	/**
	 * All lists are made unmodifiable.
	 */
	public LoadResult {
		created = Collections.unmodifiableList(created);
		reused = Collections.unmodifiableList(reused);
		resolved = Collections.unmodifiableList(resolved);
		bare = Collections.unmodifiableList(bare);
		removed = Collections.unmodifiableList(removed);
		warnings = Collections.unmodifiableList(warnings);
	}
}
