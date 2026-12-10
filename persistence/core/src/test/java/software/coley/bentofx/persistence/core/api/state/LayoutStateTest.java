package software.coley.bentofx.persistence.core.api.state;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LayoutStateTest {

	@Test
	void findDisplayNameReturnsTheDisplayNameWhenPresent() {
		final LayoutState layoutState =
				new LayoutState("Multi-Monitor", List.of());

		assertThat(layoutState.findDisplayName())
				.describedAs("findDisplayName() with a display name")
				.contains("Multi-Monitor");
	}

	@Test
	void findDisplayNameIsEmptyWhenTheLayoutHasNoDisplayName() {
		final LayoutState layoutState = LayoutState.of(List.of());

		assertThat(layoutState.findDisplayName())
				.describedAs("findDisplayName() with no display name")
				.isEmpty();
	}
}
