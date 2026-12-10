package software.coley.bentofx.persistence.core.api;

import java.time.Duration;

/**
 * A {@link LayoutSaver} that can save the layout automatically at an interval.
 *
 * <p>These methods may be called from any thread.</p>
 *
 * @author Phil Bryant
 */
public interface AutoSavingLayoutSaver extends LayoutSaver {

	/**
	 * Starts saving the layout automatically at the specified interval,
	 * replacing any interval already in effect.
	 *
	 * <p>A scheduled save should only write the layout when it has changed
	 * since the last save.</p>
	 *
	 * @param interval the time between automatic saves.
	 *
	 * @throws IllegalArgumentException if {@code interval} is zero or negative.
	 * @throws IllegalStateException if this saver has been closed.
	 */
	void enableAutoSave(Duration interval);

	/**
	 * Stops saving the layout automatically. A later call to
	 * {@link #enableAutoSave(Duration)} should start it again.
	 */
	void disableAutoSave();

	/**
	 * {@return {@code true} when this saver is saving the layout
	 * automatically, otherwise {@code false}.}
	 */
	boolean isAutoSaveEnabled();
}
