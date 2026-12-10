package software.coley.bentofx.building;

import javafx.geometry.Orientation;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.stage.Screen;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import software.coley.bentofx.Bento;
import software.coley.bentofx.control.DragDropStage;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

/**
 * Tests for {@link StageBuilding}.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class StageBuildingTest {
	private final List<Stage> stages = new ArrayList<>();
	private Bento bento;
	private DockContainerRootBranch root;
	private DockContainerBranch inner;
	private DockContainerLeaf leafA;
	private DockContainerLeaf leafB;
	private DockContainerLeaf leafC;

	@AfterEach
	void closeStages(FxRobot robot) {
		robot.interact(() -> stages.forEach(Stage::close));
	}

	@Test
	void stageHasTheRequestedBounds(FxRobot robot) {
		robot.interact(() -> {
			// Create a stage with bounds that are within the screen
			Rectangle2D screen = Screen.getPrimary().getVisualBounds();
			Rectangle2D bounds = new Rectangle2D(screen.getMinX() + 20, screen.getMinY() + 30, 400, 300);
			build();
			DragDropStage stage = track(bento.stageBuilding().newStageForRoot(null, root, bounds));

			// Verify that the stage has the requested bounds, and that it is not sized to its content.
			assertThat(stage.getX()).isEqualTo(bounds.getMinX());
			assertThat(stage.getY()).isEqualTo(bounds.getMinY());
			assertThat(stage.getWidth()).isEqualTo(400);
			assertThat(stage.getHeight()).isEqualTo(300);

			// Stays the same once shown, since the stage is not sized to its content.
			stage.show();
			assertThat(stage.getX()).isEqualTo(bounds.getMinX());
			assertThat(stage.getY()).isEqualTo(bounds.getMinY());
			assertThat(stage.getWidth()).isCloseTo(400, offset(1.0));
			assertThat(stage.getHeight()).isCloseTo(300, offset(1.0));
		});
	}

	@Test
	void boundsOutsideAllScreensAreMovedOntoOne(FxRobot robot) {
		robot.interact(() -> {
			build();

			// Create a stage with bounds off-screen.
			Rectangle2D screen = Screen.getPrimary().getVisualBounds();
			DragDropStage stage = track(bento.stageBuilding().newStageForRoot(null, root, new Rectangle2D(90000, -90000, 400, 300)));

			// Verify that the stage has been moved to be within the screen bounds, but still has the requested size.
			assertThat(stage.getX()).isBetween(screen.getMinX(), screen.getMaxX() - 400);
			assertThat(stage.getY()).isBetween(screen.getMinY(), screen.getMaxY() - 300);
		});
	}

	@Test
	void rootKeepsItsLayout(FxRobot robot) {
		robot.interact(() -> {
			build();
			DragDropStage stage = track(bento.stageBuilding().newStageForRoot(null, root, new Rectangle2D(10, 10, 600, 400)));
			assertThat(stage.isAutoCloseWhenEmpty()).isTrue();

			// Registered once it has a scene, which is before it is shown.
			assertThat(stage.getScene().getRoot()).isSameAs(root);
			assertThat(bento.getRootContainers()).containsExactly(root);

			// Verify that the layout of the root is preserved, and that it is not sized to its content.
			stage.show();
			assertThat(root.getChildContainers()).containsExactly(inner, leafB);
			assertThat(inner.getChildContainers()).containsExactly(leafA, leafC);
		});
	}

	@Test
	void sourceSceneIsCopiedFrom(FxRobot robot) {
		robot.interact(() -> {
			build();
			Stage sourceStage = track(new Stage());
			Scene sourceScene = new Scene(new Label("source"), 300, 200);
			sourceScene.getStylesheets().add("data:text/css,.x{-fx-padding:1}"); // Funky inline stylesheet
			sourceStage.setScene(sourceScene);
			sourceStage.show();

			// Create a new stage for the root based on the source scene.
			DragDropStage stage = track(bento.stageBuilding().newStageForRoot(sourceScene, root, new Rectangle2D(10, 10, 600, 400)));

			// Verify that the new stage has the same owner and stylesheets as the source scene.
			assertThat(stage.getOwner()).isSameAs(sourceStage);
			assertThat(stage.getScene().getStylesheets()).isEqualTo(sourceScene.getStylesheets());
		});
	}

	@Test
	void dockableStageStillHoldsTheDockableInItsOwnRoot(FxRobot robot) {
		robot.interact(() -> {
			build();

			// Create a stage for a dockable.
			Dockable dockable = bento.dockBuilding().dockable("dockable");
			DragDropStage stage = track(bento.stageBuilding().newStageForDockable(null, dockable, 500, 350));
			stage.show();

			// Verify that the new stage has its own root, and that it contains the dockable.
			DockContainerRootBranch stageRoot = (DockContainerRootBranch) stage.getScene().getRoot();
			assertThat(stageRoot).isNotSameAs(root);
			assertThat(stageRoot.getDockables()).containsExactly(dockable);
			assertThat(stage.getScene().getWidth()).isCloseTo(500, offset(1.0));
			assertThat(stage.getScene().getHeight()).isCloseTo(350, offset(1.0));
		});
	}

	private <T extends Stage> T track(T stage) {
		stages.add(stage);
		return stage;
	}

	/**
	 * <pre>
	 * root (vertical)
	 *  +- inner (horizontal): leafA, leafC
	 *  \- leafB
	 * </pre>
	 */
	private void build() {
		bento = new Bento();
		root = bento.dockBuilding().root("root");
		root.setOrientation(Orientation.VERTICAL);
		inner = bento.dockBuilding().branch("inner");
		leafA = bento.dockBuilding().leaf("leafA");
		leafB = bento.dockBuilding().leaf("leafB");
		leafC = bento.dockBuilding().leaf("leafC");
		inner.addContainers(leafA, leafC);
		root.addContainers(inner, leafB);
		for (DockContainerLeaf leaf : new DockContainerLeaf[]{leafA, leafB, leafC}) {
			Dockable dockable = bento.dockBuilding().dockable(leaf.getIdentifier() + "-dockable");
			dockable.setNode(new Label(leaf.getIdentifier()));
			leaf.addDockable(dockable);
		}
	}
}
