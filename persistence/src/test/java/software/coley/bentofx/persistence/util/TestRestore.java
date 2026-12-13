package software.coley.bentofx.persistence.util;

import software.coley.bentofx.Bento;
import software.coley.bentofx.persistence.LayoutPersistenceException;
import software.coley.bentofx.persistence.LayoutRestorer;
import software.coley.bentofx.persistence.LoadResult;
import software.coley.bentofx.persistence.PersistenceHooks;
import software.coley.bentofx.persistence.WindowStates;
import software.coley.bentofx.persistence.model.LayoutSnapshot;

/**
 * Restores a layout without any window being the owner of new ones, for tests that are not about windows.
 */
public final class TestRestore {
	private static final WindowStates WINDOWS = new WindowStates();

	private TestRestore() {}

	/**
	 * @param bento
	 * 		Instance to change the layout of.
	 * @param snapshot
	 * 		Layout snapshot to restore.
	 * @param hooks
	 * 		Hooks to let the application supply dockables.
	 *
	 * @return What was done.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the restore fails.
	 * @see LayoutRestorer#restore
	 */
	public static LoadResult restore(Bento bento, LayoutSnapshot snapshot, PersistenceHooks hooks) throws LayoutPersistenceException {
		return LayoutRestorer.restore(bento, snapshot, hooks, WINDOWS, () -> null);
	}
}
