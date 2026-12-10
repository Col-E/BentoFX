package software.coley.bentofx.persistence.core.api;

/**
 * Indicates that a persistence task handed to the JavaFX Application Thread
 * did not run within its allotted time.
 *
 * <p>Unlike other {@link BentoStateException}s, a timeout does not mean the
 * stored layout is unusable.</p>
 *
 * @author Phil Bryant
 */
public class BentoStateTimeoutException extends BentoStateException {

	/**
	 * Constructor.
	 * @param message describes which task timed out, and after how long.
	 */
	public BentoStateTimeoutException(final String message) {
		super(message);
	}

	/**
	 * Constructor.
	 * @param message describes which task timed out, and after how long.
	 * @param throwable the underlying failure.
	 */
	public BentoStateTimeoutException(
			final String message,
			final Throwable throwable
	) {
		super(message, throwable);
	}
}
