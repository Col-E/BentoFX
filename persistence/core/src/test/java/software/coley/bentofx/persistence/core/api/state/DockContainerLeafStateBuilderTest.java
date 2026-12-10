package software.coley.bentofx.persistence.core.api.state;

import javafx.geometry.Side;
import org.junit.jupiter.api.Test;
import software.coley.bentofx.persistence.core.api.state.DockContainerLeafState.DockContainerLeafStateBuilder;

import java.util.List;

import static javafx.geometry.Side.LEFT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DockContainerLeafStateBuilderTest {

	@Test
	void leafBuilderCapturesConfiguredValuesAndExposesImmutableChildren() {

		final String expectedSelectedDockableId = "dockable:selected";
		final String expectedLeafId = "leaf-1";
		final boolean expectedPruneWhenEmpty = true;
		final Side expectedSide = LEFT;
		final boolean expectedResizableWithParent = false;
		final boolean expectedCanSplit = true;
		final double expectedUncollapsedSizePx = 320.5;
		final boolean expectedCollapsed = false;

		DockContainerLeafState leafState = new DockContainerLeafStateBuilder(expectedLeafId)
				.setPruneWhenEmpty(expectedPruneWhenEmpty)
				.setSide(expectedSide)
				.setSelectedDockableIdentifier(expectedSelectedDockableId)
				.setResizableWithParent(expectedResizableWithParent)
				.setCanSplit(expectedCanSplit)
				.setUncollapsedSizePx(expectedUncollapsedSizePx)
				.setCollapsed(expectedCollapsed)
				.addDockableIdentifier(expectedSelectedDockableId)
				.build();

		assertThat(leafState.getIdentifier())
				.describedAs("leafState.getIdentifier()")
				.isEqualTo(expectedLeafId);

		assertThat(leafState.doPruneWhenEmpty())
				.describedAs("leafState.doPruneWhenEmpty()")
				.contains(expectedPruneWhenEmpty);

		assertThat(leafState.getSide())
				.describedAs("leafState.getSide()")
				.contains(expectedSide);

		assertThat(leafState.getSelectedDockableIdentifier())
				.describedAs("leafState.getSelectedDockableIdentifier()")
				.contains(expectedSelectedDockableId);

		assertThat(leafState.isResizableWithParent())
				.describedAs("leafState.isResizableWithParent()")
				.contains(expectedResizableWithParent);

		assertThat(leafState.isCanSplit())
				.describedAs("leafState.isCanSplit()")
				.contains(expectedCanSplit);

		assertThat(leafState.getUncollapsedSizePx())
				.describedAs("leafState.getUncollapsedSizePx()")
				.contains(expectedUncollapsedSizePx);

		assertThat(leafState.isCollapsed())
				.describedAs("leafState.isCollapsed()")
				.contains(expectedCollapsed);

		assertThat(leafState.getDockableIdentifiers())
				.describedAs("leafState.getDockableIdentifiers()")
				.containsExactly(expectedSelectedDockableId);

		final List<String> dockableIdentifiers = leafState.getDockableIdentifiers();
		assertThatThrownBy(() -> dockableIdentifiers.add(expectedSelectedDockableId))
				.describedAs("exception thrown by () -> dockableIdentifiers.add(expectedSelectedDockableId)")
				.isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void leafBuilderKeepsDockableIdentifiersInTheOrderAdded() {

		final DockContainerLeafState leafState =
				new DockContainerLeafStateBuilder("leaf-1")
						.addDockableIdentifier("dockable:second")
						.addDockableIdentifier("dockable:first")
						.build();

		assertThat(leafState.getDockableIdentifiers())
				.describedAs("leafState.getDockableIdentifiers()")
				.containsExactly("dockable:second", "dockable:first");
	}

	@SuppressWarnings("NullAway") // The purpose of this test is to ensure
	// passing a null value as a @NonNull parameter is rejected.
	@Test
	void leafBuilderRejectsANullDockableIdentifier() {

		final DockContainerLeafStateBuilder builder =
				new DockContainerLeafStateBuilder("leaf-1");

		assertThatThrownBy(() -> builder.addDockableIdentifier(null))
				.describedAs("exception thrown by () -> builder.addDockableIdentifier(null)")
				.isInstanceOf(NullPointerException.class)
				.hasMessage("dockableIdentifier");
	}
}
