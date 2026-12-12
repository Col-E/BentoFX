package software.coley.bentofx.event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import software.coley.bentofx.Bento;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.container.DockContainerLeaf;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link EventBus}.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class EventBusTest {
	@Test
	void layoutRestoringEventsBracketTheEventsInBetween(FxRobot robot) {
		robot.interact(() -> {
			Bento bento = new Bento();
			DockContainerLeaf leaf = bento.dockBuilding().leaf("leaf");
			Dockable dockable = bento.dockBuilding().dockable("dockable");

			// Track events fired
			List<DockEvent> events = new ArrayList<>();
			bento.events().addEventListener(events::add);

			// Fire persistence start/stop and in-between event for adding a dockable
			bento.events().fire(new DockEvent.LayoutRestoring());
			leaf.addDockable(dockable);
			bento.events().fire(new DockEvent.LayoutRestored());

			// They should be in the order of start, add, stop
			assertThat(events.getFirst()).isEqualTo(new DockEvent.LayoutRestoring());
			assertThat(events.getLast()).isEqualTo(new DockEvent.LayoutRestored());
			assertThat(events).contains(new DockEvent.DockableAdded(leaf, dockable));
		});
	}
}
