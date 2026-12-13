package software.coley.bentofx.persistence;

import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link WindowTracker}.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class WindowTrackerTest {
	private final List<Stage> stages = new ArrayList<>();
	private WindowTracker tracker;

	@AfterEach
	void cleanUp(FxRobot robot) {
		robot.interact(() -> {
			stages.forEach(Stage::close);
			if (tracker != null)
				tracker.close();
		});
	}

	@Test
	void aWindowThatIsShownAfterwardsIsRecorded(FxRobot robot) {
		robot.interact(() -> {
			tracker = new WindowTracker();
			Stage stage = stage(120, 80, 640, 480);
			assertThat(tracker.lastNormalBounds(stage)).as("not shown yet").isNull();

			stage.show();

			assertThat(tracker.lastNormalBounds(stage)).isEqualTo(boundsOf(stage));
			assertThat(tracker.lastNormalBounds(stage).getMinX()).isEqualTo(120);
		});
	}

	@Test
	void aWindowThatWasAlreadyShownIsRecorded(FxRobot robot) {
		robot.interact(() -> {
			Stage stage = stage(150, 90, 500, 400);
			stage.show();

			tracker = new WindowTracker();

			assertThat(tracker.lastNormalBounds(stage)).isEqualTo(boundsOf(stage));
		});
	}

	@Test
	void movingAndResizingAreFollowed(FxRobot robot) {
		robot.interact(() -> {
			tracker = new WindowTracker();
			Stage stage = stage(100, 100, 500, 400);
			stage.show();

			stage.setX(210);
			assertThat(tracker.lastNormalBounds(stage).getMinX()).isEqualTo(210);
			stage.setY(220);
			assertThat(tracker.lastNormalBounds(stage).getMinY()).isEqualTo(220);
			stage.setWidth(555);
			assertThat(tracker.lastNormalBounds(stage).getWidth()).isEqualTo(555);
			stage.setHeight(444);
			assertThat(tracker.lastNormalBounds(stage).getHeight()).isEqualTo(444);
		});
	}

	@Test
	void theFrameOfAMaximizedWindowIsNotTakenForTheBoundsItReturnsTo(FxRobot robot) {
		robot.interact(() -> {
			tracker = new WindowTracker();
			Stage stage = stage(100, 100, 500, 400);
			stage.show();
			Rectangle2D before = tracker.lastNormalBounds(stage);

			stage.setMaximized(true);

			// The window now has the bounds of the screen, and none of that is recorded.
			assertThat(boundsOf(stage)).isNotEqualTo(before);
			assertThat(tracker.lastNormalBounds(stage)).isEqualTo(before);

			stage.setX(5);
			assertThat(tracker.lastNormalBounds(stage)).as("changes while maximized").isEqualTo(before);
		});
	}

	@Test
	void boundsAreRecordedAgainOnceNotMaximized(FxRobot robot) {
		robot.interact(() -> {
			tracker = new WindowTracker();
			Stage stage = stage(100, 100, 500, 400);
			stage.show();
			stage.setMaximized(true);

			stage.setMaximized(false);
			stage.setX(333);

			assertThat(tracker.lastNormalBounds(stage).getMinX()).isEqualTo(333);
		});
	}

	@Test
	void aWindowFirstSeenMaximizedHasNoBoundsToReturnTo(FxRobot robot) {
		robot.interact(() -> {
			Stage stage = stage(100, 100, 500, 400);
			stage.show();
			stage.setMaximized(true);

			tracker = new WindowTracker();

			assertThat(tracker.lastNormalBounds(stage)).isNull();
		});
	}

	@Test
	void rememberedBoundsAreWhatIsRecordedEvenForAWindowNeverShown(FxRobot robot) {
		robot.interact(() -> {
			tracker = new WindowTracker();
			Stage stage = stage(0, 0, 100, 100);
			Rectangle2D bounds = new Rectangle2D(40, 50, 600, 300);

			tracker.remember(stage, bounds);

			assertThat(tracker.lastNormalBounds(stage)).isEqualTo(bounds);
		});
	}

	@Test
	void trackingAWindowDoesNotKeepItFromBeingCollected(FxRobot robot) {
		robot.interact(() -> tracker = new WindowTracker());
		WeakReference<Stage> reference = shownAndHidden(robot);

		// This really sucks, but it's the closest we can get to try and ensure the window is collected.
		for (int i = 0; i < 50 && reference.get() != null; i++) {
			System.gc();
			robot.interact(() -> {});
		}

		assertThat(reference.get()).isNull();
	}

	@Test
	void aClosedTrackerRecordsNothingMore(FxRobot robot) {
		robot.interact(() -> {
			tracker = new WindowTracker();
			Stage stage = stage(100, 100, 500, 400);
			stage.show();
			tracker.close();

			stage.setX(999);

			assertThat(tracker.lastNormalBounds(stage)).as("forgotten").isNull();
			Stage later = stage(1, 2, 300, 300);
			later.show();
			assertThat(tracker.lastNormalBounds(later)).as("new windows are not noticed").isNull();
		});
	}

	private static Rectangle2D boundsOf(Stage stage) {
		return new Rectangle2D(stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight());
	}

	private Stage stage(double x, double y, double width, double height) {
		Stage stage = new Stage();
		stage.setScene(new Scene(new StackPane(), 300, 200));
		stage.setX(x);
		stage.setY(y);
		stage.setWidth(width);
		stage.setHeight(height);
		stages.add(stage);
		return stage;
	}

	private WeakReference<Stage> shownAndHidden(FxRobot robot) {
		AtomicReference<WeakReference<Stage>> reference = new AtomicReference<>();
		robot.interact(() -> {
			Stage stage = new Stage();
			stage.setScene(new Scene(new StackPane(), 300, 200));
			stage.show();
			reference.set(new WeakReference<>(stage));
			stage.hide();
		});
		return reference.get();
	}
}
