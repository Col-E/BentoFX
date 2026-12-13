package software.coley.bentofx.persistence;

import org.jspecify.annotations.Nullable;

/**
 * Exception thrown when a layout cannot be persisted or restored.
 *
 * @author Matt Coley
 */
public class LayoutPersistenceException extends Exception {
	/**
	 * @param message
	 * 		Description of the failure.
	 */
	public LayoutPersistenceException(String message) {
		super(message);
	}

	/**
	 * @param message
	 * 		Description of the failure.
	 * @param cause
	 * 		What caused the failure.
	 */
	public LayoutPersistenceException(String message, @Nullable Throwable cause) {
		super(message, cause);
	}
}
