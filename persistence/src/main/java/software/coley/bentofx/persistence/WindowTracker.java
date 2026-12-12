package software.coley.bentofx.persistence;

import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.geometry.Rectangle2D;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Tracks active bento windows, and their last known bounds when not maximized.
 *
 * @author Matt Coley
 */
public final class WindowTracker implements AutoCloseable {
	private final Map<Window, Tracked> tracked = new WeakHashMap<>();
	private final ListChangeListener<Window> windowsListener = change -> {
		while (change.next())
			if (change.wasAdded())
				change.getAddedSubList().forEach(this::attach);
	};
	private boolean closed;

	/**
	 * Starts tracking every window that is showing, and every window that is shown from now on.
	 */
	WindowTracker() {
		Window.getWindows().addListener(windowsListener);
		Window.getWindows().forEach(this::attach);
	}

	/**
	 * Starts tracking a window, if it is not already being tracked.
	 *
	 * @param window
	 * 		Window to track.
	 */
	private void attach(Window window) {
		if (closed || tracked.containsKey(window))
			return;

		Tracked state = new Tracked(window);
		tracked.put(window, state);
		state.record(window);
	}

	/**
	 * @param window
	 * 		Some window.
	 *
	 * @return The last bounds the window was seen to have while not maximized.
	 * {@code null} when it has never been seen unmaximized, or has never been shown.
	 */
	public @Nullable Rectangle2D lastNormalBounds(Window window) {
		Tracked state = tracked.get(window);
		return state == null ? null : state.normal;
	}

	/**
	 * Sets the bounds the window is to be remembered as having when not maximized.
	 *
	 * @param window
	 * 		Some window.
	 * @param bounds
	 * 		Bounds the window returns to when it is not maximized.
	 */
	public void remember(Window window, Rectangle2D bounds) {
		if (closed)
			return;

		attach(window);
		Tracked state = tracked.get(window);
		if (state != null)
			state.normal = bounds;
	}

	@Override
	public void close() {
		closed = true;
		Window.getWindows().removeListener(windowsListener);
		tracked.values().forEach(Tracked::detach);
		tracked.clear();
	}

	/**
	 * What is recorded for one window.
	 */
	private static final class Tracked {
		private final WeakReference<Window> window;
		private final ChangeListener<Number> listener;
		private @Nullable Rectangle2D normal;

		private Tracked(Window window) {
			this.window = new WeakReference<>(window);
			this.listener = (observable, old, current) -> {
				Window changed = this.window.get();
				if (changed != null)
					record(changed);
			};

			window.xProperty().addListener(listener);
			window.yProperty().addListener(listener);
			window.widthProperty().addListener(listener);
			window.heightProperty().addListener(listener);
		}

		/**
		 * Records the current bounds of the window, if it is not maximized.
		 *
		 * @param current
		 * 		Window to record.
		 */
		private void record(Window current) {
			if (current instanceof Stage stage && stage.isMaximized())
				return;

			double x = current.getX();
			double y = current.getY();
			double width = current.getWidth();
			double height = current.getHeight();
			if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(width) && Double.isFinite(height))
				normal = new Rectangle2D(x, y, width, height);
		}

		/**
		 * Stops tracking the window.
		 */
		private void detach() {
			Window current = window.get();
			if (current != null) {
				current.xProperty().removeListener(listener);
				current.yProperty().removeListener(listener);
				current.widthProperty().removeListener(listener);
				current.heightProperty().removeListener(listener);
			}
		}
	}
}
