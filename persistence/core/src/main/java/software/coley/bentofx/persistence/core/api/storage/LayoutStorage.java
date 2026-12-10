package software.coley.bentofx.persistence.core.api.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Opens the streams a stored docking layout is read from and written to, and
 * reports whether the layout is stored.
 *
 * <p>An instance is a single session against one stored layout, not a lasting
 * reference to it. Whoever receives an instance owns it and is responsible for
 * closing it, so an instance should not be shared.</p>
 *
 * @author Phil Bryant
 */
public interface LayoutStorage extends AutoCloseable {

	/**
	 * {@return {@code true} when the layout is stored, otherwise {@code false}.}
	 *
	 * <p>{@code false} must mean there is no layout to read. When the answer
	 * cannot be obtained, for example because the storage cannot be reached,
	 * the implementation must throw an unchecked exception instead.</p>
	 */
	boolean exists();

	/**
	 * {@return a newly opened {@link OutputStream} for writing the layout.}
	 *
	 * <p>The caller owns the returned stream and is responsible for closing
	 * it.</p>
	 *
	 * @throws IOException if the stream cannot be opened.
	 */
	OutputStream openOutputStream() throws IOException;

	/**
	 * {@return a newly opened {@link InputStream} for reading the stored
	 * layout.}
	 *
	 * <p>The caller owns the returned stream and is responsible for closing
	 * it.</p>
	 *
	 * @throws IOException if the stream cannot be opened.
	 */
	InputStream openInputStream() throws IOException;

	/**
	 * Releases any resources this storage holds.
	 *
	 * <p>An implementation that holds resources should override this
	 * method.</p>
	 */
	@Override
	default void close() {
		// Default no-op. Implementations that own resources should override.
	}
}
