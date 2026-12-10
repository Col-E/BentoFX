package software.coley.bentofx.demo.persistence.provider;

import javafx.scene.control.Label;
import javafx.scene.effect.InnerShadow;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.dockable.DockableMenuFactory;
import software.coley.bentofx.persistence.core.api.provider.DockableContent;
import software.coley.bentofx.persistence.core.api.provider.DockableContent.DockableContentBuilder;
import software.coley.bentofx.persistence.core.api.provider.DockableContentProvider;
import software.coley.bentofx.persistence.core.api.provider.DockableMenuFactoryProvider;

import java.util.Optional;

import static javafx.scene.effect.BlurType.ONE_PASS_BOX;
import static javafx.scene.paint.Color.BLACK;

/**
 * This demo's {@link DockableContentProvider}, rebuilding the content of each
 * {@link Dockable} in a restored layout.
 *
 * <p>Constructed by the application and passed to {@code getLayoutRestorer}.</p>
 *
 * @author Phil Bryant
 */
public class BoxAppDockableContentProvider implements DockableContentProvider {

	private static final Logger logger =
			LoggerFactory.getLogger(BoxAppDockableContentProvider.class);

	private final @Nullable DockableMenuFactoryProvider dockableMenuFactoryProvider;

	/**
	 * Creates a {@code BoxAppDockableContentProvider}.
	 *
	 * @param dockableMenuFactoryProvider {@link DockableMenuFactory} to use to create
	 * {@code ContextMenu} instances.
	 */
	public BoxAppDockableContentProvider(
			final @Nullable DockableMenuFactoryProvider dockableMenuFactoryProvider
	) {
		this.dockableMenuFactoryProvider = dockableMenuFactoryProvider;
	}

	@Override
	public Optional<DockableContent> getDockableContent(
			String id
	) {
		// Built here rather than in the constructor because a DockableContent holds
		// JavaFX components, the constructor runs on the JavaFX-Launcher thread
		// where those cannot be built.
		//
		// Built fresh on every call rather than cached, because a DockableContent holds
		// one node instance and a node has one parent. Handing the same content
		// to two restores would have the second layout take the first layout's
		// content out of it, leaving a blank panel behind.
		return DockableProperties.findByIdentifier(id)
				.map(this::buildDockableContent);
	}

	/**
	 * {@return the {@link DockableContent} for the supplied
	 * {@link DockableProperties}.}
	 *
	 * @param dockableProperties the properties of the dockable to build.
	 */
	private DockableContent buildDockableContent(
			final DockableProperties dockableProperties
	) {
		final String dockableIdentifier = dockableProperties.getIdentifier();
		final boolean isDecorated = dockableProperties.isDecorated();
		final int shapeMode = dockableProperties.getShapeMode();
		final int colorIndex = dockableProperties.getColorIndex();

		final String nodeText = isDecorated ?
				"<" + dockableIdentifier + ":" + colorIndex + ">" :
				"<" + dockableIdentifier + ">";

		final DockableContentBuilder builder =
				new DockableContentBuilder(dockableIdentifier)
						.setTitle(dockableIdentifier)
						.setTooltipText(dockableProperties.getTooltipText())
						.setDockableNode(new Label(nodeText))
						.setDockableConsumer(
								BoxAppDockableContentProvider::consumeDockable
						);

		if (!isDecorated) {
			return builder.build();
		}

		builder.setDockableIconFactory(dockable -> makeIcon(shapeMode, colorIndex))
				.setDockableMenuFactory(resolveMenuFactory(dockableIdentifier));

		if (shapeMode > 0) {
			builder.setDragGroupMask(1);
			builder.setClosable(false);
		}

		return builder.build();
	}

	/**
	 * {@return the {@link DockableMenuFactory} for the identified dockable, or
	 * {@code null} when this demo was built without a menu factory provider or that
	 * provider has none for it.}
	 *
	 * @param dockableIdentifier identifies the dockable whose menu is wanted.
	 */
	private @Nullable DockableMenuFactory resolveMenuFactory(
			final String dockableIdentifier
	) {
		if (dockableMenuFactoryProvider == null) {
			return null;
		}

		return dockableMenuFactoryProvider
				.getDockableMenuFactory(dockableIdentifier)
				.orElse(null);
	}

	private static Shape makeIcon(int shapeMode, int i) {
		final int radius = 6;
		Shape icon = switch (shapeMode) {
			case 1 -> new Polygon(
					radius,
					0,
					0,
					radius * 2,
					radius * 2,
					radius * 2
			);
			case 2 -> new Rectangle(radius * 2d, radius * 2d);
			default -> new Circle(radius);
		};
		switch (i) {
			case 0 -> icon.setFill(Color.RED);
			case 1 -> icon.setFill(Color.ORANGE);
			case 2 -> icon.setFill(Color.LIME);
			case 3 -> icon.setFill(Color.CYAN);
			case 4 -> icon.setFill(Color.BLUE);
			case 5 -> icon.setFill(Color.PURPLE);
			default -> icon.setFill(Color.GREY);
		}
		icon.setEffect(
				new InnerShadow(
						ONE_PASS_BOX,
						BLACK,
						2F,
						10F,
						0,
						0
				)
		);
		return icon;
	}

	/**
	 * Callback function executed when the {@link Dockable} is created from the
	 * {@link DockableContent} returned by {@link #buildDockableContent}.
	 *
	 * @param dockable the {@link Dockable} created from the
	 * {@link DockableContent} returned by {@link #buildDockableContent}.
	 */
	private static void consumeDockable(Dockable dockable) {
		logger.debug("Consuming dockable {}", dockable);
	}
}
