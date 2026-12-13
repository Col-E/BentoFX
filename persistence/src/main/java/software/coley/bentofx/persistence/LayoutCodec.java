package software.coley.bentofx.persistence;

import software.coley.bentofx.persistence.model.LayoutSnapshot;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * Converts a {@link LayoutSnapshot} to and from bytes in some file format.
 * <p>
 * The {@code persistence} module has no format of its own, an implementation supplies it.
 *
 * @author Matt Coley
 */
public interface LayoutCodec {
	/**
	 * Writes the snapshot. The stream is flushed, and is not closed.
	 *
	 * @param snapshot
	 * 		Snapshot to write.
	 * @param out
	 * 		Stream to write to.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the snapshot cannot be written, including when the stream fails.
	 */
	void write(LayoutSnapshot snapshot, OutputStream out) throws LayoutPersistenceException;

	/**
	 * Reads a snapshot. The stream is not closed.
	 *
	 * @param in
	 * 		Stream to read from.
	 *
	 * @return The snapshot.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the input is not a valid layout, is of a version that cannot be read, or the stream fails.
	 */
	LayoutSnapshot read(InputStream in) throws LayoutPersistenceException;
}
