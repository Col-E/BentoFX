package software.coley.bentofx.persistence;

import software.coley.bentofx.Bento;
import software.coley.bentofx.persistence.model.LayoutSnapshot;

/**
 * Restores a layout without any window being the owner of new ones, for tests that are not about windows.
 */
final class TestRestore {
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
	static LoadResult restore(Bento bento, LayoutSnapshot snapshot, PersistenceHooks hooks) throws LayoutPersistenceException {
		return LayoutRestorer.restore(bento, snapshot, hooks, WINDOWS, () -> null);
	}
}
