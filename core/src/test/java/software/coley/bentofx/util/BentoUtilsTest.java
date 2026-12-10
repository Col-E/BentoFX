package software.coley.bentofx.util;

import javafx.geometry.Rectangle2D;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link BentoUtils}.
 */
class BentoUtilsTest {
	private static final Rectangle2D PRIMARY = new Rectangle2D(0, 0, 1920, 1040);
	private static final Rectangle2D RIGHT = new Rectangle2D(1920, 0, 1280, 1024);
	private static final Rectangle2D LEFT = new Rectangle2D(-1000, 100, 1000, 800);
	private static final List<Rectangle2D> SCREENS = List.of(PRIMARY, RIGHT, LEFT);

	@Test
	void boundsAlreadyOnAScreenAreUnchanged() {
		Rectangle2D bounds = new Rectangle2D(100, 200, 800, 600);
		assertThat(BentoUtils.fitToScreens(bounds, SCREENS)).isEqualTo(bounds);
	}

	@Test
	void boundsOnASecondaryScreenStayThere() {
		Rectangle2D bounds = new Rectangle2D(2000, 50, 500, 400);
		assertThat(BentoUtils.fitToScreens(bounds, SCREENS)).isEqualTo(bounds);
		Rectangle2D negative = new Rectangle2D(-900, 150, 500, 400);
		assertThat(BentoUtils.fitToScreens(negative, SCREENS)).isEqualTo(negative);
	}

	@Test
	void boundsHangingOffAnEdgeAreMovedBackOn() {
		Rectangle2D fitted = BentoUtils.fitToScreens(new Rectangle2D(1700, 900, 500, 400), List.of(PRIMARY));
		assertThat(fitted).isEqualTo(new Rectangle2D(1420, 640, 500, 400));

		fitted = BentoUtils.fitToScreens(new Rectangle2D(-100, -50, 500, 400), List.of(PRIMARY));
		assertThat(fitted).isEqualTo(new Rectangle2D(0, 0, 500, 400));
	}

	@Test
	void boundsOnNoScreenAreMovedToThePrimaryScreen() {
		Rectangle2D fitted = BentoUtils.fitToScreens(new Rectangle2D(10000, 10000, 500, 400), SCREENS);
		assertThat(fitted).isEqualTo(new Rectangle2D(1420, 640, 500, 400));
	}

	@Test
	void boundsAreFitToTheScreenTheyOverlapTheMost() {
		// 100px on the primary, 400px on the right.
		Rectangle2D fitted = BentoUtils.fitToScreens(new Rectangle2D(1820, 100, 500, 300), SCREENS);
		assertThat(fitted).isEqualTo(new Rectangle2D(1920, 100, 500, 300));
	}

	@Test
	void boundsLargerThanTheScreenAreShrunk() {
		Rectangle2D fitted = BentoUtils.fitToScreens(new Rectangle2D(300, 300, 5000, 3000), List.of(PRIMARY));
		assertThat(fitted).isEqualTo(PRIMARY);
	}
}
