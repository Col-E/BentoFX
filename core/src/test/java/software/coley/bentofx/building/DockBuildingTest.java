package software.coley.bentofx.building;

import javafx.scene.control.ContextMenu;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import software.coley.bentofx.Bento;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerLeafMenuFactory;
import software.coley.bentofx.layout.container.DockContainerRootBranch;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link DockBuilding}.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class DockBuildingTest {
	private static final DockContainerLeafMenuFactory MENU_FACTORY = leaf -> new ContextMenu();

	@Test
	void leafInitializerRunsForEveryLeafWithItsIdentifier(FxRobot robot) {
		robot.interact(() -> {
			// Set up an initializer that records the identifiers of leaves created.
			DockBuilding builder = new Bento().dockBuilding();
			List<String> seen = new ArrayList<>();
			builder.setLeafInitializer(leaf -> seen.add(leaf.getIdentifier()));

			builder.leaf("named");
			DockContainerLeaf generated = builder.leaf();

			// The initializer should have run for both leaves,
			// and the generated leaf should have a generated identifier.
			assertThat(seen).containsExactly("named", generated.getIdentifier());
		});
	}

	@Test
	void branchInitializerRunsForBranchesAndRoots(FxRobot robot) {
		robot.interact(() -> {
			// Set up an initializer that records the identifiers of branches and roots, but not leaves.
			DockBuilding builder = new Bento().dockBuilding();
			List<String> seen = new ArrayList<>();
			builder.setBranchInitializer(branch -> seen.add(branch.getIdentifier()));

			// Create a branch, root, and leaf.
			builder.branch("branch");
			DockContainerRootBranch root = builder.root("root");
			builder.leaf("leaf");

			// The leaf should not have been initialized, but the branch and root should have been.
			assertThat(seen).containsExactly("branch", "root");
			assertThat(root).isNotNull();
		});
	}

	@Test
	void initializerSetsUpWhatTheCreatorCanStillChange(FxRobot robot) {
		robot.interact(() -> {
			// Set up initializers that set properties on the containers.
			DockBuilding builder = new Bento().dockBuilding();
			builder.setLeafInitializer(leaf -> {
				leaf.setMenuFactory(MENU_FACTORY);
				leaf.setPruneWhenEmpty(false);
			});
			builder.setBranchInitializer(branch -> branch.setPruneWhenEmpty(false));

			// Create containers, and verify that the initializers ran on them.
			DockContainerLeaf leaf = builder.leaf("leaf");
			DockContainerBranch branch = builder.branch("branch");
			assertThat(leaf.getMenuFactory()).isSameAs(MENU_FACTORY);
			assertThat(leaf.doPruneWhenEmpty()).isFalse();
			assertThat(branch.doPruneWhenEmpty()).isFalse();

			// Now change the properties, and verify that they can be changed after the initializer ran.
			leaf.setPruneWhenEmpty(true);
			assertThat(leaf.doPruneWhenEmpty()).isTrue();
		});
	}

	@Test
	void initializerCanBeRemoved(FxRobot robot) {
		robot.interact(() -> {
			DockBuilding builder = new Bento().dockBuilding();

			// Set up then clear the initializer, so it should not run on the next leaf created.
			builder.setLeafInitializer(leaf -> leaf.setMenuFactory(MENU_FACTORY));
			builder.setLeafInitializer(null);

			// Create a leaf, and verify that the initializer did not run on it.
			assertThat(builder.leaf("leaf").getMenuFactory()).isNull();
		});
	}

	@Test
	void initializersApplyToContainersCreatedByASubclass(FxRobot robot) {
		robot.interact(() -> {
			// Subclass the builder to create a custom leaf type.
			Bento bento = new Bento() {
				@Override
				protected DockBuilding newDockBuilding() {
					Bento self = this;
					return new DockBuilding(self) {
						@Override
						protected DockContainerLeaf newLeaf(String identifier) {
							return new CustomLeaf(self, identifier);
						}
					};
				}
			};

			// Set up an initializer that sets a property on the leaf.
			bento.dockBuilding().setLeafInitializer(leaf -> leaf.setMenuFactory(MENU_FACTORY));

			// Create a leaf, and verify that the initializer ran on it.
			DockContainerLeaf leaf = bento.dockBuilding().leaf("leaf");
			assertThat(leaf).isInstanceOf(CustomLeaf.class);
			assertThat(leaf.getMenuFactory()).isSameAs(MENU_FACTORY);
		});
	}

	@Test
	void containersCreatedForANewWindowAreInitialized(FxRobot robot) {
		robot.interact(() -> {
			// Setup initializers
			Bento bento = new Bento();
			bento.dockBuilding().setLeafInitializer(leaf -> leaf.setMenuFactory(MENU_FACTORY));
			bento.dockBuilding().setBranchInitializer(branch -> branch.setPruneWhenEmpty(false));

			// Make a new stage
			var stage = bento.stageBuilding().newStageForDockable(null, bento.dockBuilding().dockable("dockable"), 300, 200);
			try {
				// The new stage should have a root and leaf, and both should have been initialized.
				DockContainerRootBranch root = (DockContainerRootBranch) stage.getScene().getRoot();
				DockContainerLeaf leaf = (DockContainerLeaf) root.getChildContainers().getFirst();
				assertThat(leaf.getMenuFactory()).isSameAs(MENU_FACTORY);
				assertThat(root.doPruneWhenEmpty()).isFalse();
			} finally {
				stage.close();
			}
		});
	}

	private static class CustomLeaf extends DockContainerLeaf {
		CustomLeaf(Bento bento, String identifier) {
			super(bento, identifier);
		}
	}
}
