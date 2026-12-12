package software.coley.bentofx.persistence;

import javafx.geometry.Rectangle2D;
import org.junit.jupiter.api.Test;
import software.coley.bentofx.persistence.WindowStates.ApplyPlan;
import software.coley.bentofx.persistence.model.WindowData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for where {@link WindowStates#plan} puts a window.
 *
 * @see WindowStatesTest
 */
class WindowStatesPlanTest {
	private static final Rectangle2D PRIMARY = new Rectangle2D(0, 0, 1920, 1040);
	private static final Rectangle2D RIGHT = new Rectangle2D(1920, 0, 1280, 1024);
	private static final Rectangle2D LEFT = new Rectangle2D(-1000, 100, 1000, 800);
	private static final List<Rectangle2D> SCREENS = List.of(PRIMARY, RIGHT, LEFT);

	@Test
	void aWindowOnAScreenIsLeftWhereItIs() {
		ApplyPlan plan = WindowStates.plan(normal(100, 200, 800, 600), SCREENS);
		assertThat(plan.bounds()).isEqualTo(new Rectangle2D(100, 200, 800, 600));
		assertThat(plan.maximize()).isFalse();
		assertThat(WindowStates.plan(normal(2000, 50, 500, 400), SCREENS).bounds()).isEqualTo(new Rectangle2D(2000, 50, 500, 400));
	}

	@Test
	void aWindowOnAScreenThatIsGoneIsMovedToOneThatIsThere() {
		// It was on a second screen to the right, which is no longer connected.
		ApplyPlan plan = WindowStates.plan(normal(3000, 100, 800, 600), List.of(PRIMARY));
		assertThat(plan.bounds()).isEqualTo(new Rectangle2D(1120, 100, 800, 600));
		assertThat(plan.maximize()).isFalse();
	}

	@Test
	void aWindowTooBigForTheScreenIsShrunk() {
		assertThat(WindowStates.plan(normal(0, 0, 5000, 3000), List.of(PRIMARY)).bounds()).isEqualTo(PRIMARY);
	}

	@Test
	void aMaximizedWindowGoesToTheScreenItWasOn() {
		// Its bounds to return to are on the primary screen, but it was maximized on the right one.
		Rectangle2D normal = new Rectangle2D(100, 100, 800, 600);
		ApplyPlan plan = WindowStates.plan(maximized(normal, RIGHT), SCREENS);
		assertThat(plan.maximize()).isTrue();
		assertThat(plan.bounds()).as("moved onto the screen it will maximize on").isEqualTo(new Rectangle2D(1920, 100, 800, 600));
	}

	@Test
	void aMaximizedWindowWhoseScreenChangedResolutionGoesToTheMostOverlappedScreen() {
		// The right screen was 1280x1024 and is now a bit different. Its visual bounds no longer match.
		Rectangle2D changedRight = new Rectangle2D(1920, 0, 1600, 900);
		Rectangle2D savedScreen = RIGHT;
		ApplyPlan plan = WindowStates.plan(maximized(new Rectangle2D(2000, 50, 500, 400), savedScreen), List.of(PRIMARY, changedRight));
		assertThat(plan.maximize()).isTrue();
		assertThat(plan.bounds()).isEqualTo(new Rectangle2D(2000, 50, 500, 400));
		assertThat(changedRight.contains(plan.bounds())).isTrue();
	}

	@Test
	void aMaximizedWindowWhoseScreenIsGoneGoesToTheScreenItsBoundsAreMostlyOn() {
		// Saved on the right screen, which is gone. Its bounds happen to be on the left screen.
		ApplyPlan plan = WindowStates.plan(maximized(new Rectangle2D(-900, 150, 500, 400), RIGHT), List.of(PRIMARY, LEFT));
		assertThat(plan.maximize()).isTrue();
		assertThat(plan.bounds()).isEqualTo(new Rectangle2D(-900, 150, 500, 400));
	}

	@Test
	void aMaximizedWindowWithNothingToMatchGoesToThePrimaryScreen() {
		// The screen is gone, and so is the place its bounds were.
		ApplyPlan plan = WindowStates.plan(maximized(new Rectangle2D(5000, 5000, 800, 600), new Rectangle2D(4000, 4000, 2000, 1500)), SCREENS);
		assertThat(plan.maximize()).isTrue();
		assertThat(PRIMARY.contains(plan.bounds())).isTrue();
	}

	@Test
	void aMaximizedWindowWithoutAScreenUsesItsOwnBounds() {
		WindowData data = new WindowData(2000, 50, 500, 400, true, null);
		assertThat(WindowStates.plan(data, SCREENS).bounds()).isEqualTo(new Rectangle2D(2000, 50, 500, 400));
		assertThat(WindowStates.plan(data, List.of(PRIMARY)).bounds()).isEqualTo(new Rectangle2D(1420, 50, 500, 400));
	}

	@Test
	void aWindowOverTwoScreensTakesTheOneItIsMostlyOn() {
		// 100px of the width is on the primary screen and 400px on the right one.
		WindowData data = normal(1820, 100, 500, 300);
		assertThat(WindowStates.plan(data, SCREENS).bounds()).isEqualTo(new Rectangle2D(1920, 100, 500, 300));
		WindowData wasMaximized = new WindowData(1820, 100, 500, 300, true, null);
		assertThat(WindowStates.plan(wasMaximized, SCREENS).bounds().getMinX()).isEqualTo(1920);
	}

	@Test
	void whenTwoScreensAreOverlappedTheSameTheEarlierWins() {
		WindowData data = new WindowData(1820, 100, 200, 300, true, null);
		assertThat(WindowStates.plan(data, SCREENS).bounds().getMinX()).as("primary first, moved fully onto it").isEqualTo(1720);
		assertThat(WindowStates.plan(data, List.of(RIGHT, PRIMARY)).bounds().getMinX()).as("right first").isEqualTo(1920);
	}

	@Test
	void theMaximizedBoundsAreInsideTheChosenScreenOnly() {
		// Bounds that overhang two screens are brought entirely onto the chosen one.
		Rectangle2D overhanging = new Rectangle2D(1800, 100, 500, 300);
		ApplyPlan plan = WindowStates.plan(maximized(overhanging, PRIMARY), SCREENS);
		assertThat(PRIMARY.contains(plan.bounds())).isTrue();
		assertThat(plan.bounds().getWidth()).isEqualTo(500);
	}

	@Test
	void thereMustBeAScreen() {
		assertThatThrownBy(() -> WindowStates.plan(normal(0, 0, 10, 10), List.of())).isInstanceOf(IllegalArgumentException.class);
	}

	private static WindowData normal(double x, double y, double width, double height) {
		return new WindowData(x, y, width, height, false, null);
	}

	private static WindowData maximized(Rectangle2D normal, Rectangle2D screen) {
		return new WindowData(normal.getMinX(), normal.getMinY(), normal.getWidth(), normal.getHeight(), true, screen);
	}
}
