package software.coley.bentofx.layout.container;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import software.coley.bentofx.Bento;
import software.coley.bentofx.building.DockBuilding;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Coverage for {@link DockContainerLeaf#toggleCollapse(software.coley.bentofx.dockable.Dockable)}.
 *
 * @author Phil Bryant
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class DockContainerLeafTest {
	private static final String LEAF_ID = "leaf-toggle-collapse";

	/**
	 * An unparented leaf must report its own (unchanged) collapsed state rather than throw.
	 */
	@Test
	void toggleCollapseReturnsFalseRatherThanThrowingWhenLeafHasNoParent(final FxRobot robot) {
		robot.interact(() -> {
			final Bento bento = new Bento();
			final DockBuilding dockBuilding = bento.dockBuilding();

			final DockContainerLeaf leaf = dockBuilding.leaf(LEAF_ID);

			assertThat(leaf.toggleCollapse(null))
					.describedAs("toggleCollapse result for an unparented leaf")
					.isFalse();
		});
	}
}
