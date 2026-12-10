package software.coley.bentofx.dockable;

import javafx.beans.property.Property;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import software.coley.bentofx.Bento;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link Dockable}.
 */
@ExtendWith(ApplicationExtension.class)
@ResourceLock(value = "javafx-toolkit", mode = ResourceAccessMode.READ_WRITE)
class DockableTest {
	@ParameterizedTest(name = "{0}")
	@MethodSource("lazyProperties")
	void materializingAPropertyDoesNotChangeItsDefault(LazyProperty<?> lazy, FxRobot robot) {
		// Lazily created properties must start with the same value the plain getter reports.
		// Otherwise, calling the property getter would change the dockable's behavior.
		robot.interact(() -> {
			Dockable dockable = newDockable();
			assertThat(lazy.getter().apply(dockable)).isEqualTo(lazy.defaultValue());

			assertThat(lazy.property().apply(dockable).getValue()).isEqualTo(lazy.defaultValue());
			assertThat(lazy.getter().apply(dockable)).isEqualTo(lazy.defaultValue());
		});
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("lazyProperties")
	void explicitValueSurvivesMaterializingTheProperty(LazyProperty<?> lazy, FxRobot robot) {
		// A value set before the property exists must be the one the property starts with.
		robot.interact(() -> {
			Dockable dockable = newDockable();
			Object value = lazy.explicitValue().get();
			lazy.setUnchecked(dockable, value);

			assertThat(lazy.property().apply(dockable).getValue()).isEqualTo(value);
			assertThat(lazy.getter().apply(dockable)).isEqualTo(value);
		});
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("lazyProperties")
	@SuppressWarnings({"unchecked", "rawtypes"})
	void valueSetThroughThePropertyIsReportedByTheGetter(LazyProperty<?> lazy, FxRobot robot) {
		// A value set through the property must be the one the getter reports.
		robot.interact(() -> {
			Dockable dockable = newDockable();
			Object value = lazy.explicitValue().get();
			((Property) lazy.property().apply(dockable)).setValue(value);

			assertThat(lazy.getter().apply(dockable)).isEqualTo(value);
		});
	}

	@Test
	void propertiesAreKeptPerDockable() {
		Bento bento = new Bento();
		Dockable first = bento.dockBuilding().dockable("dockable-properties-1");
		Dockable second = bento.dockBuilding().dockable("dockable-properties-2");

		assertThat(first.hasProperties()).isFalse();
		assertThat(second.hasProperties()).isFalse();
		first.getProperties().put("key", "value");

		assertThat(first.getProperties()).containsEntry("key", "value");
		assertThat(first.getProperties()).isSameAs(first.getProperties());

		assertThat(first.hasProperties()).isTrue();
		assertThat(second.hasProperties()).isFalse();
	}

	private static Dockable newDockable() {
		return new Bento().dockBuilding().dockable("dockable");
	}

	/**
	 * @return Every property that is created on first use.
	 */
	static Stream<LazyProperty<?>> lazyProperties() {
		DockableIconFactory icon = dockable -> null;
		DockableMenuFactory menu = dockable -> null;
		return Stream.of(
				new LazyProperty<>("title", Dockable::titleProperty, Dockable::getTitle,
						Dockable::setTitle, "", () -> "Title"),
				new LazyProperty<>("tooltip", Dockable::tooltipProperty, Dockable::getTooltip,
						Dockable::setTooltip, null, () -> new Tooltip("Tooltip")),
				new LazyProperty<>("iconFactory", Dockable::iconFactoryProperty, Dockable::getIconFactory,
						Dockable::setIconFactory, null, () -> icon),
				new LazyProperty<>("contextMenuFactory", Dockable::contextMenuFactoryProperty, Dockable::getContextMenuFactory,
						Dockable::setContextMenuFactory, null, () -> menu),
				new LazyProperty<>("node", Dockable::nodeProperty, Dockable::getNode,
						Dockable::setNode, null, Label::new),
				new LazyProperty<>("container", Dockable::containerProperty, Dockable::getContainer,
						Dockable::setContainer, null, () -> new Bento().dockBuilding().leaf("leaf")),
				new LazyProperty<>("dragGroupMask", Dockable::dragGroupMaskProperty, Dockable::getDragGroupMask,
						(dockable, mask) -> dockable.setDragGroupMask(mask.intValue()), 0, () -> 7),
				new LazyProperty<>("closable", Dockable::closableProperty, Dockable::isClosable,
						Dockable::setClosable, true, () -> false),
				new LazyProperty<>("canBeDragged", Dockable::canBeDraggedProperty, Dockable::isCanBeDragged,
						Dockable::setCanBeDragged, true, () -> false),
				new LazyProperty<>("canBeDroppedToNewWindow", Dockable::canBeDroppedToNewWindowProperty, Dockable::isCanBeDroppedToNewWindow,
						Dockable::setCanBeDroppedToNewWindow, true, () -> false)
		);
	}

	/** Lazy property definition to wrap a dockable property, its getter, and its setter. */
	private record LazyProperty<T>(String name,
	                               Function<Dockable, ? extends Property<T>> property,
	                               Function<Dockable, ? extends T> getter,
	                               BiConsumer<Dockable, T> setter,
	                               @Nullable T defaultValue,
	                               Supplier<? extends T> explicitValue) {
		@SuppressWarnings("unchecked")
		void setUnchecked(Dockable dockable, Object value) {
			setter.accept(dockable, (T) value);
		}

		@Override
		public String toString() {
			return name;
		}
	}
}
