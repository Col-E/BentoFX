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
import software.coley.bentofx.persistence.model.WindowData;
import software.coley.bentofx.util.BentoUtils;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link WindowStates} on real windows.
 *
 * @see WindowStatesPlanTest
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class WindowStatesTest {
	private final List<Stage> stages = new ArrayList<>();
	private WindowStates states;

	@AfterEach
	void cleanUp(FxRobot robot) {
		robot.interact(() -> {
			stages.forEach(Stage::close);
			if (states != null)
				states.close();
		});
	}

	@Test
	void aWindowThatIsNotMaximizedIsSavedWithItsBounds(FxRobot robot) {
		robot.interact(() -> {
			states = new WindowStates();
			Stage stage = stage();
			stage.setX(120);
			stage.setY(90);
			stage.setWidth(700);
			stage.setHeight(500);
			stage.show();

			assertThat(states.capture(stage)).isEqualTo(new WindowData(120, 90, 700, 500, false, null));
		});
	}

	@Test
	void aWindowThatWasNeverShownHasNoState(FxRobot robot) {
		robot.interact(() -> {
			states = new WindowStates();
			assertThat(states.capture(stage())).isNull();
		});
	}

	@Test
	void aMaximizedWindowIsSavedWithTheBoundsItReturnsToAndItsScreen(FxRobot robot) {
		robot.interact(() -> {
			states = new WindowStates();
			Stage stage = stage();
			stage.setX(120);
			stage.setY(90);
			stage.setWidth(700);
			stage.setHeight(500);
			stage.show();

			stage.setMaximized(true);

			WindowData data = states.capture(stage);
			assertThat(data.maximized()).isTrue();
			assertThat(new Rectangle2D(data.x(), data.y(), data.width(), data.height()))
					.isEqualTo(new Rectangle2D(120, 90, 700, 500));
			assertThat(data.screenBounds()).isEqualTo(screen());
		});
	}

	@Test
	void aWindowFirstSeenMaximizedIsSavedWithTheFrameItHas(FxRobot robot) {
		robot.interact(() -> {
			Stage stage = stage();
			stage.show();
			stage.setMaximized(true);
			states = new WindowStates();

			WindowData data = states.capture(stage);

			assertThat(data.maximized()).isTrue();
			assertThat(data.width()).isEqualTo(stage.getWidth());
			assertThat(data.screenBounds()).isEqualTo(screen());
		});
	}

	@Test
	void savedBoundsAreAppliedAndSaveAgain(FxRobot robot) {
		robot.interact(() -> {
			states = new WindowStates();
			Stage stage = stage();
			stage.show();
			WindowData saved = new WindowData(140, 110, 640, 480, false, null);

			states.apply(stage, saved);

			assertThat(stage.isMaximized()).isFalse();
			assertThat(states.capture(stage)).isEqualTo(saved);
		});
	}

	@Test
	void boundsOffEveryScreenAreMovedOnToOne(FxRobot robot) {
		robot.interact(() -> {
			states = new WindowStates();
			Stage stage = stage();
			stage.show();

			states.apply(stage, new WindowData(50_000, 50_000, 640, 480, false, null));

			assertThat(screen().contains(new Rectangle2D(stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight()))).isTrue();
		});
	}

	@Test
	void aMaximizedStateMaximizesTheWindowAndKeepsTheBoundsItReturnsTo(FxRobot robot) {
		robot.interact(() -> {
			states = new WindowStates();
			Stage stage = stage();
			stage.show();
			Rectangle2D screen = screen();
			WindowData saved = new WindowData(140, 110, 640, 480, true, screen);

			states.apply(stage, saved);

			assertThat(stage.isMaximized()).isTrue();
			assertThat(states.capture(stage)).isEqualTo(saved);
		});
	}

	@Test
	void aWindowThatIsNotShownYetCanBeGivenAMaximizedState(FxRobot robot) {
		robot.interact(() -> {
			states = new WindowStates();
			Stage stage = stage();
			WindowData saved = new WindowData(140, 110, 640, 480, true, screen());

			states.apply(stage, saved);
			stage.show();

			assertThat(stage.isMaximized()).isTrue();
			assertThat(states.capture(stage)).as("the bounds it returns to were never seen, so they were remembered").isEqualTo(saved);
		});
	}

	@Test
	void aMaximizedWindowGivenANormalStateIsNotMaximizedAnyMore(FxRobot robot) {
		robot.interact(() -> {
			states = new WindowStates();
			Stage stage = stage();
			stage.show();
			stage.setMaximized(true);
			WindowData saved = new WindowData(60, 70, 500, 400, false, null);

			states.apply(stage, saved);

			assertThat(stage.isMaximized()).isFalse();
			assertThat(states.capture(stage)).isEqualTo(saved);
		});
	}

	private Stage stage() {
		Stage stage = new Stage();
		stage.setScene(new Scene(new StackPane(), 300, 200));
		stages.add(stage);
		return stage;
	}

	private static Rectangle2D screen() {
		return BentoUtils.getScreenBounds().getFirst();
	}
}
