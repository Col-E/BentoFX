package software.coley.bentofx.persistence.model;

import javafx.geometry.Rectangle2D;
import org.jspecify.annotations.Nullable;

/**
 * State of the window a root container is shown in.
 *
 * @param x
 * 		Window x position.
 * @param y
 * 		Window y position.
 * @param width
 * 		Window width.
 * @param height
 * 		Window height.
 * @param maximized
 * 		Whether the window is maximized.
 * @param screenBounds
 * 		Visual bounds of the screen the window was maximized on. Only present when {@code maximized} is {@code true}.
 *
 * @author Matt Coley
 */
public record WindowData(double x, double y, double width, double height,
                         boolean maximized, @Nullable Rectangle2D screenBounds) {
	/**
	 * @throws IllegalArgumentException
	 * 		When a position is not finite, a size is negative or not finite,
	 * 		or a screen is given for a window that is not maximized.
	 */
	public WindowData {
		ModelChecks.finite(x, "x");
		ModelChecks.finite(y, "y");
		ModelChecks.nonNegative(width, "width");
		ModelChecks.nonNegative(height, "height");
		if (screenBounds != null && !maximized)
			throw new IllegalArgumentException("Screen bounds are only saved for a maximized window");
	}
}
