package software.coley.bentofx.persistence.core.api.provider;

import javafx.scene.Group;
import javafx.scene.Node;
import nl.jqno.equalsverifier.EqualsVerifier;
import org.junit.jupiter.api.Test;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.persistence.core.api.provider.DockableContent.DockableContentBuilder;

import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Equality for {@link DockableContent}, whose node and functional fields have no
 * value equality of their own.
 */
class DockableContentTest {

	@Test
	void dockableContentHonoursTheEqualsContract() {
		EqualsVerifier
				.configure()
				.usingGetClass()
				.forClass(DockableContent.class)
				// EqualsVerifier has to build the node field itself here, and left to
				// its own devices it recurses through the JavaFX scene-graph object
				// graph. Group is the cheapest Node that constructs without a
				// started toolkit.
				.withPrefabValues(Node.class, new Group(), new Group())
				.verify();
	}

	@Test
	void functionalFieldsCompareByIdentity() {
		final Consumer<Dockable> sharedConsumer = dockable -> {
			// Intentionally empty: only this lambda's identity matters here.
		};

		final DockableContent first = new DockableContentBuilder("Dummy")
				.setTitle("Explorer")
				.setDockableConsumer(sharedConsumer)
				.build();

		final DockableContent sameConsumer = new DockableContentBuilder("Dummy")
				.setTitle("Explorer")
				.setDockableConsumer(sharedConsumer)
				.build();

		final DockableContent equivalentButDistinctConsumer =
				new DockableContentBuilder("Dummy")
						.setTitle("Explorer")
						.setDockableConsumer(dockable -> {
							// Behaves like sharedConsumer but is a separate object.
						})
						.build();

		assertThat(first)
				.describedAs("dockable contents sharing one consumer instance")
				.isEqualTo(sameConsumer)
				.hasSameHashCodeAs(sameConsumer)
				.describedAs("dockable contents with equivalent but distinct consumers")
				.isNotEqualTo(equivalentButDistinctConsumer);
	}

	@Test
	void emptyDockableContentsAreEqual() {
		assertThat(new DockableContentBuilder("Dummy").build())
				.describedAs("dockable content with no values set")
				.isEqualTo(new DockableContentBuilder("Dummy").build());

		assertThat(new DockableContentBuilder("Dummy").build())
				.describedAs("dockable content with no values set versus one with a title")
				.isNotEqualTo(new DockableContentBuilder("Dummy").setTitle("Explorer").build());
	}
}
