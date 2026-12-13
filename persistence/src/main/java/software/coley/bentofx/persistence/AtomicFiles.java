package software.coley.bentofx.persistence;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Writes files so that a failure never leaves a partly written file in place of a good one.
 *
 * @author Matt Coley
 */
final class AtomicFiles {
	private AtomicFiles() {}

	/**
	 * Replaces the file with the given content.
	 * <p>
	 * The content is written to a temporary file next to the target, and that is moved over the target.
	 * If anything fails the target is as it was, and the temporary file is deleted.
	 *
	 * @param target
	 * 		File to replace, or create. The parent directory must already exist.
	 * @param content
	 * 		Content to write.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the file cannot be written.
	 */
	static void write(Path target, byte[] content) throws LayoutPersistenceException {
		Path absolute = target.toAbsolutePath();
		Path directory = absolute.getParent();
		Path temp = null;
		try {
			temp = Files.createTempFile(directory, absolute.getFileName() + ".", ".tmp");
			try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
				ByteBuffer buffer = ByteBuffer.wrap(content);
				while (buffer.hasRemaining())
					channel.write(buffer);

				// Without this the move can be done before the content is on disk, and a crash leaves an empty file.
				channel.force(true);
			}
			try {
				Files.move(temp, absolute, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (NoSuchFileException e) {
			// Only the temp file is created in the directory before the move, so this is the directory.
			if (temp == null)
				throw new LayoutPersistenceException("The layout cannot be saved to '" + target
						+ "', as the directory '" + directory + "' does not exist", e);
			throw failure(target, e);
		} catch (IOException e) {
			throw failure(target, e);
		} finally {
			if (temp != null)
				try {
					Files.deleteIfExists(temp);
				} catch (IOException ignored) {
					// Nothing more can be done, and the failure that matters is the one being thrown.
				}
		}
	}

	private static LayoutPersistenceException failure(Path target, IOException e) {
		return new LayoutPersistenceException("The layout cannot be saved to '" + target + "': " + e, e);
	}
}
