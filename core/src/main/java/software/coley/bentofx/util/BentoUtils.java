package software.coley.bentofx.util;

import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.css.Selector;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.stage.Screen;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.control.HeaderPane;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Various utilities for bento internals.
 *
 * @author Matt Coley
 */
public class BentoUtils {
	/**
	 * @param side
	 * 		Some side.
	 *
	 * @return Respective orientation if it were to be used for a {@link HeaderPane}.
	 */
	public static Orientation sideToOrientation(@Nullable Side side) {
		return switch (side) {
			case TOP, BOTTOM -> Orientation.HORIZONTAL;
			case LEFT, RIGHT -> Orientation.VERTICAL;
			case null -> Orientation.HORIZONTAL;
		};
	}

	/**
	 * @param target
	 * 		Some target to base calculations in.
	 * @param x
	 * 		Target x.
	 * @param y
	 * 		Target y.
	 *
	 * @return The closest side for the given target position in the given region.
	 */
	@Nullable
	public static Side computeClosestSide(Region target, double x, double y) {
		double w = target.getWidth();
		double h = target.getHeight();
		double mw = w / 2;
		double mh = h / 2;

		Point2D top = new Point2D(mw, 0);
		Point2D bottom = new Point2D(mw, h);
		Point2D left = new Point2D(0, mh);
		Point2D right = new Point2D(w, mh);
		Point2D center = new Point2D(mw, mh);
		Point2D[] candidates = new Point2D[]{center, top, bottom, left, right};
		final @Nullable Side[] sides = new @Nullable Side[]{null, Side.TOP, Side.BOTTOM, Side.LEFT, Side.RIGHT};
		int closest = 0;
		double closestDistance = Double.MAX_VALUE;
		for (int i = 0; i < candidates.length; i++) {
			Point2D candidate = candidates[i];
			double distance = candidate.distance(x, y);
			if (distance < closestDistance) {
				closest = i;
				closestDistance = distance;
			}
		}

		return sides[closest];
	}

	/**
	 * Find all children with the given type in the given parent.
	 * <p>
	 * The search does not continue for children that match the type. For instance if you had five
	 * {@link BorderPane} embedded in a row all, only the top-most {@link BorderPane} would be yielded here.
	 *
	 * @param parent
	 * 		Parent to search in.
	 * @param nodeType
	 * 		Type of children to find.
	 *
	 * @return All matching children of any level with the given type.
	 */
	@SuppressWarnings("unchecked")
	public static <T> List<T> getCastChildren(Parent parent, Class<T> nodeType) {
		return (List<T>) getChildren(parent, nodeType);
	}

	/**
	 * Find all children with the given type in the given parent.
	 * <p>
	 * The search does not continue for children that match the type. For instance if you had five
	 * {@link BorderPane} embedded in a row all, only the top-most {@link BorderPane} would be yielded here.
	 *
	 * @param parent
	 * 		Parent to search in.
	 * @param nodeType
	 * 		Type of children to find.
	 *
	 * @return All matching children of any level with the given type.
	 */
	public static List<Node> getChildren(Parent parent, Class<?> nodeType) {
		List<Node> list = new ArrayList<>();
		visitAndMatchChildren(parent, nodeType, list);
		return list;
	}

	/**
	 * Find all children with the given CSS selector in the given parent.
	 * <p>
	 * The search does not continue for children that match the selector. For instance if you had five
	 * panes embedded in a row all with the same selector, only the top-most pane would be yielded here.
	 *
	 * @param parent
	 * 		Parent to search in.
	 * @param cssSelector
	 * 		CSS selector of children to find.
	 *
	 * @return All matching children of any level with the given CSS selector.
	 */
	public static List<Node> getChildren(Parent parent, String cssSelector) {
		Selector selector = Selector.createSelector(cssSelector);
		List<Node> list = new ArrayList<>();
		visitAndMatchChildren(parent, selector, list);
		return list;
	}

	private static void visitAndMatchChildren(Parent parent,
	                                          Selector selector,
	                                          List<Node> list) {
		for (Node node : parent.getChildrenUnmodifiable()) {
			if (selector.applies(node)) {
				list.add(node);
			} else if (node instanceof Parent childParent) {
				visitAndMatchChildren(childParent, selector, list);
			}
		}
	}

	private static void visitAndMatchChildren(Parent parent,
	                                          Class<?> nodeType,
	                                          List<Node> list) {
		for (Node node : parent.getChildrenUnmodifiable()) {
			if (nodeType.isAssignableFrom(node.getClass())) {
				list.add(node);
			} else if (node instanceof Parent childParent) {
				visitAndMatchChildren(childParent, nodeType, list);
			}
		}
	}

	/**
	 * @return Bounds of all screens in the current environment. The primary screen is always first.
	 */
	public static List<Rectangle2D> getScreenBounds() {
		Screen primary = Screen.getPrimary();
		List<Rectangle2D> bounds = new ArrayList<>();
		bounds.add(primary.getVisualBounds());
		for (Screen screen : Screen.getScreens())
			if (!screen.equals(primary))
				bounds.add(screen.getVisualBounds());
		return bounds;
	}

	/**
	 * Picks the screen that the given bounds overlap the most.
	 *
	 * @param bounds
	 * 		Bounds of some window.
	 * @param screens
	 * 		Bounds of the screens to choose from. Must not be empty. The first should be the primary screen.
	 *
	 * @return The screen with the largest overlapping area. When two overlap equally the earlier one is chosen.
	 * When none overlap, the first screen is returned.
	 *
	 * @throws java.util.NoSuchElementException
	 * 		When there are no screens.
	 */
	public static Rectangle2D bestScreen(Rectangle2D bounds, List<Rectangle2D> screens) {
		Rectangle2D screen = screens.getFirst();
		double largestOverlap = 0;
		for (Rectangle2D candidate : screens) {
			double overlapWidth = Math.min(bounds.getMaxX(), candidate.getMaxX()) - Math.max(bounds.getMinX(), candidate.getMinX());
			double overlapHeight = Math.min(bounds.getMaxY(), candidate.getMaxY()) - Math.max(bounds.getMinY(), candidate.getMinY());
			double overlap = Math.max(0, overlapWidth) * Math.max(0, overlapHeight);
			if (overlap > largestOverlap) {
				largestOverlap = overlap;
				screen = candidate;
			}
		}
		return screen;
	}

	/**
	 * Moves the given bounds so that they are fully within one of the given screens.
	 * The screen is chosen with {@link #bestScreen(Rectangle2D, List)}.
	 *
	 * @param bounds
	 * 		Bounds of some window.
	 * @param screens
	 * 		Bounds of the areas the window can be placed within. Must not be empty. The first should be the primary screen.
	 *
	 * @return Bounds that are fully within one of the given screens, and shrunk if they are larger than that screen.
	 */
	public static Rectangle2D fitToScreens(Rectangle2D bounds, List<Rectangle2D> screens) {
		Rectangle2D screen = bestScreen(bounds, screens);
		double width = Math.min(bounds.getWidth(), screen.getWidth());
		double height = Math.min(bounds.getHeight(), screen.getHeight());
		double x = Math.clamp(bounds.getMinX(), screen.getMinX(), screen.getMaxX() - width);
		double y = Math.clamp(bounds.getMinY(), screen.getMinY(), screen.getMaxY() - height);
		return new Rectangle2D(x, y, width, height);
	}

	/**
	 * Schedules some action to be run later when a {@link Node} is attached to a {@link Scene}.
	 *
	 * @param node
	 * 		Node to operate on.
	 * @param action
	 * 		Action to run on the node when it is attached to a scene.
	 * @param <T>
	 * 		Node type.
	 */
	public static <T extends Node> void scheduleWhenShown(T node, Consumer<T> action) {
		// Already showing, do the action immediately.
		Scene scene = node.getScene();
		if (scene != null) {
			action.accept(node);
			return;
		}

		// Schedule again when the node is attached to a scene.
		node.sceneProperty().addListener(new ChangeListener<>() {
			@Override
			public void changed(ObservableValue<? extends Scene> observable, Scene oldScene, @Nullable Scene newScene) {
				if (newScene != null) {
					node.sceneProperty().removeListener(this);

					// We schedule the action rather than handling things immediately.
					// The layout pass still needs to run, and if we operated now some properties like dimensions
					// would not be up-to-date with the expectations of when the target node is "showing".
					Platform.runLater(() -> {
						action.accept(node);

						//In the case that these actions were queued immediately after the final layout pass,
						//requestLayout to execute the queued action so that they aren't
						//idling until another layout pass occurs.
						//Another layout pass being the user moving a divider, collapsing a header, etc.
						if (node instanceof Parent parent) {
							Runnable postListener = new Runnable() {
								@Override
								public void run() {
									newScene.removePostLayoutPulseListener(this);
									parent.requestLayout();
								}
							};
							newScene.addPostLayoutPulseListener(postListener);
						}

					});
				}
			}
		});
	}
}
