package software.coley.bentofx.persistence;

import javafx.geometry.Rectangle2D;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.persistence.model.WindowData;
import software.coley.bentofx.util.BentoUtils;

import java.util.List;

/**
 * Saves and restores the state of windows.
 *
 * @author Matt Coley
 */
public final class WindowStates implements AutoCloseable {
	private final WindowTracker tracker = new WindowTracker();

	/**
	 * @param window
	 * 		Some window.
	 *
	 * @return The state of the window, or {@code null} if it has none to save, such as a window that has not been shown.
	 */
	public @Nullable WindowData capture(Window window) {
		boolean maximized = window instanceof Stage stage && stage.isMaximized();
		Rectangle2D current = bounds(window);
		if (!maximized)
			return current == null ? null : new WindowData(current.getMinX(), current.getMinY(),
					current.getWidth(), current.getHeight(), false, null);

		// The bounds to return to were recorded before the window was maximized.
		// If it was never seen not maximized the frame it has now is the best there is.
		Rectangle2D normal = tracker.lastNormalBounds(window);
		if (normal == null)
			normal = current;
		if (normal == null)
			return null;

		Rectangle2D screen = current == null ? null : BentoUtils.bestScreen(current, BentoUtils.getScreenBounds());
		return new WindowData(normal.getMinX(), normal.getMinY(), normal.getWidth(), normal.getHeight(), true, screen);
	}

	/**
	 * Applies saved state to a window, moving it to the right place and maximizing it if needed.
	 *
	 * @param window
	 * 		Window to change.
	 * @param data
	 * 		Saved state.
	 */
	public void apply(Window window, WindowData data) {
		ApplyPlan plan = plan(data, BentoUtils.getScreenBounds());
		Rectangle2D bounds = plan.bounds();
		if (window instanceof Stage stage && stage.isMaximized() && !plan.maximize())
			stage.setMaximized(false);
		window.setX(bounds.getMinX());
		window.setY(bounds.getMinY());
		window.setWidth(bounds.getWidth());
		window.setHeight(bounds.getHeight());

		// The window may not be shown yet, or may already be maximized,
		// so there may be no time at which it is seen at these.
		tracker.remember(window, bounds);
		if (plan.maximize() && window instanceof Stage stage)
			stage.setMaximized(true);
	}

	/**
	 * @param data
	 * 		Saved state.
	 * @param screens
	 * 		Bounds of the screens there are now, with the primary first.
	 *
	 * @return What to do with the window.
	 *
	 * @throws IllegalArgumentException
	 * 		When there are no screens.
	 */
	public static ApplyPlan plan(WindowData data, List<Rectangle2D> screens) {
		if (screens.isEmpty())
			throw new IllegalArgumentException("There are no screens");

		// If not maximized, the window is put where it was, or as close as possible to that on the current screens.
		Rectangle2D saved = new Rectangle2D(data.x(), data.y(), data.width(), data.height());
		if (!data.maximized())
			return new ApplyPlan(BentoUtils.fitToScreens(saved, screens), false);

		// For maximized windows, mostly the same, but with the addition
		// of the screen it was maximized on, if that screen still exists.
		Rectangle2D screen = null;
		Rectangle2D savedScreen = data.screenBounds();
		if (savedScreen != null)
			screen = overlapped(savedScreen, screens);
		if (screen == null)
			screen = overlapped(saved, screens);
		if (screen == null)
			screen = screens.getFirst();

		// The bounds the window returns to are brought onto that screen, so it also maximizes there.
		return new ApplyPlan(BentoUtils.fitToScreens(saved, List.of(screen)), true);
	}

	/**
	 * @param bounds
	 * 		Bounds to check.
	 * @param screens
	 * 		Screens to check against.
	 *
	 * @return The screen that overlaps the bounds, or {@code null} if none do.
	 */
	private static @Nullable Rectangle2D overlapped(Rectangle2D bounds, List<Rectangle2D> screens) {
		return screens.stream().anyMatch(bounds::intersects) ? BentoUtils.bestScreen(bounds, screens) : null;
	}

	/**
	 * @param window
	 * 		Window to get the bounds of.
	 *
	 * @return The bounds of the window, or {@code null} if it has no finite bounds.
	 */
	private static @Nullable Rectangle2D bounds(Window window) {
		double x = window.getX(), y = window.getY(), width = window.getWidth(), height = window.getHeight();
		if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(width) || !Double.isFinite(height))
			return null;
		return new Rectangle2D(x, y, width, height);
	}

	@Override
	public void close() {
		tracker.close();
	}

	/**
	 * Where a window is to be put, as worked out by {@link #plan}.
	 *
	 * @param bounds
	 * 		Bounds to give the window. When maximizing these are what the window returns to.
	 * @param maximize
	 * 		Whether the window is then maximized.
	 */
	public record ApplyPlan(Rectangle2D bounds, boolean maximize) {}
}
