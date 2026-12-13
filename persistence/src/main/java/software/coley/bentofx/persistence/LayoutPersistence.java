package software.coley.bentofx.persistence;

import javafx.application.Platform;
import javafx.scene.Scene;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Bento;
import software.coley.bentofx.persistence.model.FormatVersion;
import software.coley.bentofx.persistence.model.LayoutSnapshot;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Saves the layout of a {@link Bento} instance, and restores it.
 * <pre>{@code
 * LayoutCodec codec = new GsonLayoutCodec();
 * LayoutPersistence persistence = new LayoutPersistence(bento, codec, () -> stage.getScene());
 * persistence.load(path); // Call this before the main window is first shown, if possible.
 * ...
 * persistence.save(path);
 * }</pre>
 * Some details to note:
 * <ul>
 *     <li>Every operation that touches the layout needs to be called on the JavaFX application thread, and throws
 *     {@link IllegalStateException} otherwise.</li>
 *     <li>Saving and loading read and write the file on the JavaFX application thread too.
 *     The files are small, and it lets the layout be saved from a window's close request.</li>
 *     <li>A failure that stops an operation is a {@link LayoutPersistenceException}.
 *     A problem with a single item of a loaded layout does not stop it, and is reported in the {@link LoadResult}.</li>
 *     <li>A load that fails when the file is read or decoded changes nothing.
 *     One that fails once it is changing the layout has no rollback, and leaves the layout part way restored.
 *     See {@link #restore(LayoutSnapshot)}.</li>
 * </ul>
 *
 * @author Matt Coley
 */
public final class LayoutPersistence implements AutoCloseable {
	private final Bento bento;
	private final LayoutCodec codec;
	private final Supplier<@Nullable Scene> ownerScene;
	private final WindowStates windows;
	private PersistenceHooks hooks = new PersistenceHooks() {};
	private @Nullable Path lastPath;

	/**
	 * Starts tracking the windows that are showing, so the size they have before being maximized is known.
	 *
	 * @param bento
	 * 		Instance to save and restore the layout of.
	 * @param codec
	 * 		Format of the files.
	 * @param ownerScene
	 * 		Gives the scene of the window that owns the windows made when a layout is loaded,
	 * 		for roots that are not live. Usually the scene of the main window.
	 * 		If it gives {@code null}, the windows have no owner, and a warning is added to the {@link LoadResult}.
	 *
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 */
	public LayoutPersistence(Bento bento, LayoutCodec codec, Supplier<@Nullable Scene> ownerScene) {
		requireFxThread();
		this.bento = bento;
		this.codec = codec;
		this.ownerScene = ownerScene;
		this.windows = new WindowStates();
	}

	/**
	 * @param hooks
	 * 		Hooks to let the application add its own data to what is saved,
	 * 		supply the dockables of what is loaded, and change the state before it is applied.
	 */
	public void setHooks(PersistenceHooks hooks) {
		this.hooks = hooks;
	}

	/**
	 * @return The layout as it is now, which can be kept in memory and given to {@link #restore(LayoutSnapshot)}.
	 *
	 * @throws LayoutPersistenceException
	 * 		When an identifier is used more than once, or a hook fails.
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 */
	public LayoutSnapshot capture() throws LayoutPersistenceException {
		requireFxThread();
		return LayoutCapture.capture(bento, hooks, windows);
	}

	/**
	 * Makes the layout match the snapshot. Dockables and containers that are live are reused, and moved. Ones that
	 * are not live are made, and a root that is not live is given a window. Ones that the snapshot does not have
	 * are removed, which forcibly closes relevant dockables.
	 * <p>
	 * {@link software.coley.bentofx.event.DockEvent.LayoutRestoring} and
	 * {@link software.coley.bentofx.event.DockEvent.LayoutRestored} are fired around the change. The second is fired
	 * after pruning is done, even if the restoration fails, and means the model is restored, not that the layout
	 * has settled. Sizes that can only be set once the layout is computed may not have been by then.
	 * Neither is fired if the snapshot nor the live layout is refused before anything is changed.
	 * <p>
	 * There is no rollback. When this fails once it is changing the layout, the layout is left part way restored.
	 * <p>
	 * Changing the children of a split pane that has been laid out, and resizing it before the next layout,
	 * can make JavaFX lose its divider positions. If the main window is resized by the saved state, load before
	 * it is first shown.
	 *
	 * @param snapshot
	 * 		Snapshot to restore.
	 *
	 * @return What was done.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the snapshot is of a version that cannot be read, the live layout uses an identifier more than once,
	 * 		or a hook fails.
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 */
	public LoadResult restore(LayoutSnapshot snapshot) throws LayoutPersistenceException {
		requireFxThread();
		if (!FormatVersion.CURRENT.isReadable(snapshot.version()))
			throw new LayoutPersistenceException("The layout is of version " + snapshot.version()
					+ ", and only version " + FormatVersion.CURRENT.major() + ".x can be read");
		return LayoutRestorer.restore(bento, snapshot, hooks, windows, ownerScene);
	}

	/**
	 * Saves the layout as it is now. The layout is encoded in memory first, and then replaces the file, so a failure
	 * leaves any file that is there as it was. The directory of the file must exist.
	 *
	 * @param path
	 * 		File to write.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the layout cannot be captured or encoded, or the file cannot be written.
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 * @see #saveNow()
	 */
	public void save(Path path) throws LayoutPersistenceException {
		requireFxThread();

		LayoutSnapshot snapshot = capture();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		codec.write(snapshot, out);
		AtomicFiles.write(path, out.toByteArray());

		lastPath = path;
	}

	/**
	 * Saves the layout to the file last used by {@link #save(Path)} or {@link #load(Path)}.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the layout cannot be saved.
	 * @throws IllegalStateException
	 * 		When there is no such file, or not called on the JavaFX application thread.
	 */
	public void saveNow() throws LayoutPersistenceException {
		requireFxThread();
		if (lastPath == null)
			throw new IllegalStateException("There is no file to save to, as none has been saved or loaded");
		save(lastPath);
	}

	/**
	 * Reads a layout from a file, and {@link #restore(LayoutSnapshot) restores} it.
	 * A file that cannot be read or decoded changes nothing in the layout.
	 *
	 * @param path
	 * 		File to read.
	 *
	 * @return What was done.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the file cannot be read, is not a layout, or the layout cannot be restored.
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 */
	public LoadResult load(Path path) throws LayoutPersistenceException {
		requireFxThread();

		byte[] content;
		try {
			content = Files.readAllBytes(path); // Closes the file, so a save straight after is not blocked by it.
		} catch (IOException e) {
			throw new LayoutPersistenceException("The layout cannot be loaded from '" + path + "': " + e, e);
		}

		LoadResult result = restore(codec.read(new ByteArrayInputStream(content)));
		lastPath = path;
		return result;
	}

	/**
	 * @return The file last saved to or loaded from successfully, or {@code null} if there is none.
	 */
	public @Nullable Path lastPath() {
		return lastPath;
	}

	/**
	 * Stops tracking windows. Does not change the layout.
	 */
	@Override
	public void close() {
		windows.close();
	}

	private static void requireFxThread() {
		if (!Platform.isFxApplicationThread())
			throw new IllegalStateException("The layout must be used on the JavaFX application thread");
	}
}
