package software.coley.bentofx.persistence;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.util.Duration;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Bento;
import software.coley.bentofx.persistence.model.FormatVersion;
import software.coley.bentofx.persistence.model.LayoutSnapshot;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Saves the layout of a {@link Bento} instance, and restores it.
 * <pre>{@code
 * LayoutCodec codec = new GsonLayoutCodec();
 * LayoutPersistence persistence = new LayoutPersistence(bento, codec, () -> stage.getScene());
 * persistence.load(path);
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
 *     <li>{@link #autosave(Duration, Consumer) Autosave} keeps the file up to date. Call {@link #shutdown()} when
 *     the application exits.</li>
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
	private volatile @Nullable Path lastPath;

	// Autosave. Everything but the writer is used on the FX thread. The lock is held while encoding and writing, so
	// the codec is never used by two threads, and two writes never interleave on the file.
	private final Object writeLock = new Object();
	private volatile @Nullable LayoutSnapshot lastWritten;
	private @Nullable Timeline autosaveTimer;
	private @Nullable Consumer<LayoutPersistenceException> onError;
	private @Nullable ExecutorService writer;
	private @Nullable Future<?> pendingWrite;
	private boolean shutDown;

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
		synchronized (writeLock) { // If autosave is writing, this waits for it.
			write(path, snapshot);
		}
		lastPath = path;
	}

	/**
	 * Encodes and writes the snapshot, and remembers it as what the file has.
	 *
	 * @param path
	 * 		File to write.
	 * @param snapshot
	 * 		Snapshot to write.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the snapshot cannot be encoded, or the file cannot be written.
	 */
	private void write(Path path, LayoutSnapshot snapshot) throws LayoutPersistenceException {
		assert Thread.holdsLock(writeLock);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		codec.write(snapshot, out);
		AtomicFiles.write(path, out.toByteArray());
		lastWritten = snapshot;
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
		synchronized (writeLock) { // If autosave is writing, this waits for it.
			try {
				content = Files.readAllBytes(path); // Closes the file, so a save straight after is not blocked by it.
			} catch (IOException e) {
				throw new LayoutPersistenceException("The layout cannot be loaded from '" + path + "': " + e, e);
			}
		}

		LayoutSnapshot snapshot = codec.read(new ByteArrayInputStream(content));
		LoadResult result = restore(snapshot);
		lastPath = path;
		lastWritten = snapshot; // The file has what was loaded, so autosave has nothing to write until it changes.
		return result;
	}

	/**
	 * @return The file last saved to or loaded from successfully, or {@code null} if there is none.
	 */
	public @Nullable Path lastPath() {
		return lastPath;
	}

	/**
	 * Starts saving the layout to {@link #lastPath()} every interval, if it has changed since it was last saved,
	 * loaded, or written by autosave. A call replaces any autosave already started.
	 *
	 * @param interval
	 * 		Time between checks of the layout.
	 * @param onError
	 * 		Called when the layout cannot be captured, encoded, or written.
	 *
	 * @throws IllegalArgumentException
	 * 		When the interval is not positive.
	 * @throws IllegalStateException
	 * 		When there is no file to save to, as none has been saved or loaded, or {@link #shutdown()} has been called,
	 * 		or not called on the JavaFX application thread.
	 * @see #stopAutosave()
	 */
	public void autosave(Duration interval, Consumer<LayoutPersistenceException> onError) {
		requireFxThread();

		if (interval.lessThanOrEqualTo(Duration.ZERO))
			throw new IllegalArgumentException("The interval must be positive: " + interval);
		if (shutDown)
			throw new IllegalStateException("Shut down already");
		if (lastPath == null)
			throw new IllegalStateException("There is no file to save to, as none has been saved or loaded");

		stopAutosave();

		this.onError = onError;
		autosaveTimer = new Timeline(new KeyFrame(interval, e -> tick()));
		autosaveTimer.setCycleCount(Animation.INDEFINITE);
		autosaveTimer.play();
	}

	/**
	 * Stops {@link #autosave(Duration, Consumer) autosave}.
	 *
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 */
	public void stopAutosave() {
		requireFxThread();

		if (autosaveTimer != null) {
			autosaveTimer.stop();
			autosaveTimer = null;
		}
	}

	/**
	 * Checks if the layout has changed, and if it has, starts writing it.
	 */
	void tick() {
		requireFxThread();

		Path path = lastPath;
		Consumer<LayoutPersistenceException> errors = onError;
		if (shutDown || path == null || errors == null)
			return;

		// Wait for a write that is running.
		// Whatever changed meanwhile is seen by the next tick.
		if (pendingWrite != null && !pendingWrite.isDone())
			return;

		// Snapshot and abort if there were no changes since the last time we wrote.
		LayoutSnapshot snapshot;
		try {
			snapshot = capture();
		} catch (LayoutPersistenceException e) {
			errors.accept(e);
			return;
		}
		if (snapshot.equals(lastWritten))
			return;

		if (writer == null) {
			writer = Executors.newSingleThreadExecutor(task -> {
				Thread thread = new Thread(task, "bento-layout-autosave");
				thread.setDaemon(true);
				return thread;
			});
		}
		pendingWrite = writer.submit(() -> {
			try {
				synchronized (writeLock) {
					// If shut down, the final save is what writes, and if the file is not the one this was
					// started for, then what this writes is not what it has.
					if (!shutDown && path.equals(lastPath))
						write(path, snapshot);
				}
			} catch (LayoutPersistenceException e) {
				Platform.runLater(() -> errors.accept(e));
			} catch (RuntimeException e) {
				Platform.runLater(() -> errors.accept(new LayoutPersistenceException("The layout could not be written: " + e, e)));
			}
		});
	}

	/**
	 * Waits for the write that is running, if there is one. For tests.
	 */
	void awaitWrite() {
		Future<?> write = pendingWrite;
		if (write != null)
			try {
				write.get();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (ExecutionException e) {
				throw new AssertionError(e);
			}
	}

	/**
	 * Stops any {@link #autosave(Duration, Consumer) autosave interval action}, then saves the layout one last time to
	 * {@link #lastPath()}, if there is one, and waits until it is written.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the last save fails. Autosave is stopped regardless.
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 */
	public void shutdown() throws LayoutPersistenceException {
		requireFxThread();

		// Only do this once.
		if (shutDown)
			return;
		shutDown = true;

		stopAutosave();
		stopWriter();

		// A write that is running holds the lock, so this waits for it.
		// One that has not started will see the shutdown, and not write.
		if (lastPath != null)
			saveNow();
	}

	private void stopWriter() {
		if (writer != null) {
			writer.shutdown();
			writer = null;
		}
	}

	/**
	 * Stops {@link #autosave(Duration, Consumer) autosave}, and stops tracking windows.
	 * Does not change the layout, and does not save it, see {@link #shutdown()}.
	 */
	@Override
	public void close() {
		requireFxThread();

		shutDown = true;

		stopAutosave();
		stopWriter();

		windows.close();
	}

	private static void requireFxThread() {
		if (!Platform.isFxApplicationThread())
			throw new IllegalStateException("The layout must be used on the JavaFX application thread");
	}
}
