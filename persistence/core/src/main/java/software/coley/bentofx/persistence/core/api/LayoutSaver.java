package software.coley.bentofx.persistence.core.api;

/**
 * Saves a docking layout.
 *
 * @author Phil Bryant
 */
public interface LayoutSaver extends AutoCloseable {

	/**
	 * Saves the current docking layout.
	 *
	 * <p>Capturing the layout requires the JavaFX Application Thread, so this
	 * method must be called while the JavaFX toolkit is running.</p>
	 *
	 * <p>Only root branches attached to a {@code Scene} are saved. An
	 * implementation should not replace a stored layout with an empty
	 * capture.</p>
	 *
	 * @throws BentoStateException when the layout cannot be saved.
	 */
	void saveLayout() throws BentoStateException;

	/**
	 * Releases resources held by this saver, saving the layout first when the
	 * implementation supports it.
	 *
	 * <p>This method should be called while the JavaFX toolkit is running, so
	 * that the layout can still be captured. An implementation must not wait
	 * indefinitely for the JavaFX Application Thread.</p>
	 */
	@Override
	default void close() {
		// Default no-op. Implementations that own resources should override.
	}
}
