package software.coley.bentofx.persistence.core.api.provider;

import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Identifiable;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.dockable.DockableIconFactory;
import software.coley.bentofx.dockable.DockableMenuFactory;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Represents the properties and factories the application supplies for
 * constructing a {@code Dockable}.
 *
 * <p>Instances are immutable. An instance holds the {@link Node} and the
 * factories it was built with, so it should be created and used on the JavaFX
 * Application Thread.</p>
 *
 * @author Phil Bryant
 */
public class DockableContent implements Identifiable {

	private final String identifier;
	private final @Nullable Node dockableNode;
	private final @Nullable String title;
	private final @Nullable String tooltip;
	private final @Nullable DockableIconFactory dockableIconFactory;
	private final @Nullable DockableMenuFactory dockableMenuFactory;
	private final @Nullable Integer dragGroupMask;
	private final @Nullable Boolean isClosable;
	private final @Nullable Consumer<Dockable> dockableConsumer;

	// This is a read-only class whose attributes are set using the constructor.
	@SuppressWarnings("java:S107")
	private DockableContent(
			final String identifier,
			final @Nullable Node dockableNode,
			final @Nullable String title,
			final @Nullable String tooltip,
			final @Nullable DockableIconFactory dockableIconFactory,
			final @Nullable DockableMenuFactory dockableMenuFactory,
			final @Nullable Integer dragGroupMask,
			final @Nullable Boolean isClosable,
			final @Nullable Consumer<Dockable> dockableConsumer
	) {
		this.identifier = identifier;
		this.dockableNode = dockableNode;
		this.title = title;
		this.tooltip = tooltip;
		this.dockableIconFactory = dockableIconFactory;
		this.dockableMenuFactory = dockableMenuFactory;
		this.dragGroupMask = dragGroupMask;
		this.isClosable = isClosable;
		this.dockableConsumer = dockableConsumer;
	}

	/**
	 * {@return the identifier for the dockable that is being contained.}
	 */
	@Override
	public String getIdentifier() {
		return identifier;
	}

	/**
	 * {@return an {@link Optional} containing the {@link Node} to display when
	 * the dockable is selected, an empty {@code Optional} when no
	 * {@link Node} was provided when building this {@link DockableContent}.}
	 */
	public Optional<Node> getDockableNode() {
		return Optional.ofNullable(dockableNode);
	}

	/**
	 * {@return an {@link Optional} containing the text for the
	 * {@link Dockable}'s {@code Header}, an empty {@link Optional} when no text
	 * was provided when building this {@link DockableContent}.}
	 */
	public Optional<String> getTitle() {
		return Optional.ofNullable(title);
	}

	/**
	 * {@return an {@link Optional} containing the text to display when hovering
	 * the mouse over the {@link Dockable}'s {@code Header}, an empty
	 * {@link Optional} when no tooltip text was provided when building this
	 * {@link DockableContent}.}
	 */
	public Optional<String> getTooltipText() {
		return Optional.ofNullable(tooltip);
	}

	/**
	 * {@return an {@link Optional} containing the {@link DockableIconFactory}
	 * for creating the {@link Node} graphic in the {@link Dockable}'s
	 * {@code Header}, an empty {@code Optional} when no
	 * {@link DockableIconFactory} was provided when building this
	 * {@link DockableContent}.}
	 */
	public Optional<DockableIconFactory> getDockableIconFactory() {
		return Optional.ofNullable(dockableIconFactory);
	}

	/**
	 * {@return an {@link Optional} containing {@link DockableMenuFactory} for
	 * creating the context menu for a {@link Dockable}, an empty {@link Optional}
	 * when no {@link DockableMenuFactory} was provided when building this
	 * {@link DockableContent}.}
	 */
	public Optional<DockableMenuFactory> getDockableMenuFactory() {
		return Optional.ofNullable(dockableMenuFactory);
	}

	/**
	 * {@return an {@link Optional} containing the drag group mask for the
	 * {@link Dockable}, an empty {@code Optional} when no drag drop group mask
	 * was provided when building this {@link DockableContent}.}
	 */
	public Optional<Integer> getDragGroupMask() {
		return Optional.ofNullable(dragGroupMask);
	}

	/**
	 * {@return an {@link Optional} containing {@code true} if the dockable is
	 * closable, {@code false} if not, and an empty {@link Optional} if
	 * closability was not specified when building this {@link DockableContent}.}
	 */
	public Optional<Boolean> isClosable() {
		return Optional.ofNullable(isClosable);
	}

	/**
	 * {@return an {@link Optional} containing the {@link Consumer} to call with
	 * the {@link Dockable} once it has been added to the docking layout, or an
	 * empty {@code Optional} when no {@link Consumer} was provided when building
	 * this {@link DockableContent}.}
	 */
	public Optional<Consumer<Dockable>> getDockableConsumer() {
		return Optional.ofNullable(dockableConsumer);
	}

	/**
	 * Compares every field this class carries.
	 *
	 * @param o the object to compare against, may be {@code null}.
	 *
	 * @return {@code true} when {@code o} has exactly this runtime type and equal
	 * values for every field.
	 */
	@Override
	public boolean equals(final @Nullable Object o) {
		if (this == o) {
			return true;
		}

		// The instanceof narrows the type for the compiler; the class comparison
		// settles the exact-runtime-type check.
		if (!(o instanceof final DockableContent that) || getClass() != that.getClass()) {
			return false;
		}

		return Objects.equals(identifier, that.identifier)
				&& Objects.equals(dockableNode, that.dockableNode)
				&& Objects.equals(dockableIconFactory, that.dockableIconFactory)
				&& Objects.equals(dockableMenuFactory, that.dockableMenuFactory)
				&& Objects.equals(dockableConsumer, that.dockableConsumer)
				&& Objects.equals(title, that.title)
				&& Objects.equals(tooltip, that.tooltip)
				&& Objects.equals(dragGroupMask, that.dragGroupMask)
				&& Objects.equals(isClosable, that.isClosable);
	}

	/**
	 * {@return a hash code consistent with {@link #equals(Object)}.}
	 */
	@Override
	public int hashCode() {
		return Objects.hash(
				identifier,
				dockableNode,
				dockableIconFactory,
				dockableMenuFactory,
				dockableConsumer,
				title,
				tooltip,
				dragGroupMask,
				isClosable
		);
	}

	/**
	 * Builds a {@link DockableContent}.
	 *
	 * <p>A builder is not thread-safe and should be used from a single thread.</p>
	 */
	public static class DockableContentBuilder {

		private final String identifier;
		private @Nullable Node dockableNode;
		private @Nullable String title;
		private @Nullable String tooltipText;
		private @Nullable DockableIconFactory dockableIconFactory;
		private @Nullable DockableMenuFactory dockableMenuFactory;
		private @Nullable Integer dragGroupMask;
		private @Nullable Boolean isClosable;
		private @Nullable Consumer<Dockable> dockableConsumer;

		/**
		 * Constructor.
		 * @param identifier the {@link Dockable} identifier.
		 */
		public DockableContentBuilder(String identifier) {
			this.identifier = identifier;
		}
		/**
		 * {@return this builder for chaining method calls.}
		 * @param dockableNode {@link Node} to display when the dockable is
		 * selected, {@code null} when no {@link Node} is to be displayed.
		 * @see Dockable#setNode(Node)
		 */
		public DockableContentBuilder setDockableNode(
				final @Nullable Node dockableNode
		) {
			this.dockableNode = dockableNode;
			return this;
		}

		/**
		 * {@return this builder for chaining method calls.}
		 * @param title the text for the {@link Dockable}'s {@code Header},
		 * {@code null} when no text should be used for the {@link Dockable}.
		 * @see Dockable#setTitle(String)
		 */
		public DockableContentBuilder setTitle(
				final @Nullable String title
		) {
			this.title = title;
			return this;
		}

		/**
		 * {@return this builder for chaining method calls.}
		 * @param tooltipText the text to display when hovering the mouse over
		 * the {@link Dockable}'s {@code Header}, {@code null} when no tooltip
		 * should be displayed.
		 * @see Tooltip#setText(String)
		 * @see Dockable#setTooltip(Tooltip)
		 */
		public DockableContentBuilder setTooltipText(
				final @Nullable String tooltipText
		) {
			this.tooltipText = tooltipText;
			return this;
		}

		/**
		 * {@return this builder for chaining method calls.}
		 * @param dockableIconFactory {@link DockableIconFactory} for creating a
		 * {@link Node} graphic, {@code null} when no {@link DockableIconFactory}
		 * is to be set.
		 * @see Dockable#setIconFactory(DockableIconFactory)
		 */
		public DockableContentBuilder setDockableIconFactory(
				final @Nullable DockableIconFactory dockableIconFactory
		) {
			this.dockableIconFactory = dockableIconFactory;
			return this;
		}

		/**
		 * {@return this builder for chaining method calls.}
		 * @param dockableMenuFactory {@link DockableMenuFactory} for creating
		 * the context menu for a {@link Dockable}, {@code null} when no
		 * {@link DockableMenuFactory} is to be set.
		 * @see Dockable#setContextMenuFactory(DockableMenuFactory)
		 */
		public DockableContentBuilder setDockableMenuFactory(
				final @Nullable DockableMenuFactory dockableMenuFactory
		) {
			this.dockableMenuFactory = dockableMenuFactory;
			return this;
		}

		/**
		 * {@return this builder for chaining method calls.}
		 * @param dragGroupMask drag group mask, {@code null} when no drag group
		 * mask is to be set.
		 * @see Dockable#setDragGroupMask(int)
		 */
		public DockableContentBuilder setDragGroupMask(
				final @Nullable Integer dragGroupMask
		) {
			this.dragGroupMask = dragGroupMask;
			return this;
		}

		/**
		 * {@return this builder for chaining method calls.}
		 * @param isClosable {@code true} if the dockable is closable,
		 * {@code false} if not closable, and {@code null} when closability is
		 * not to be specified.
		 * @see Dockable#setClosable(boolean)
		 */
		public DockableContentBuilder setClosable(
				@Nullable Boolean isClosable
		) {
			this.isClosable = isClosable;
			return this;
		}

		/**
		 * Specifies the {@link Consumer} to call with the {@link Dockable} once
		 * it has been added to the docking layout. By then the other values in
		 * this {@link DockableContent} have been applied to it.
		 *
		 * <p>The {@link Consumer} is how an application reaches the
		 * {@link Dockable} to change its properties while the application runs.
		 * It can keep the reference, or bind the {@link Dockable}'s properties,
		 * such as {@link Dockable#titleProperty()}, to the application's own
		 * model. A binding or listener added here should be removed when the
		 * {@link Dockable} closes, for example with
		 * {@link Dockable#addCloseListener}.</p>
		 *
		 * <p>Changes to a {@link Dockable} should only be made on the JavaFX
		 * Application Thread.</p>
		 *
		 * @param dockableConsumer the {@link Consumer} to call with the
		 * {@link Dockable}, or {@code null} when no {@link Consumer} is to be
		 * called.
		 * @return this builder for chaining method calls.
		 */
		public DockableContentBuilder setDockableConsumer(
				@Nullable Consumer<Dockable> dockableConsumer
		) {
			this.dockableConsumer = dockableConsumer;
			return this;
		}

		/**
		 * {@return a {@link DockableContent} holding the values set on this
		 * builder.}
		 */
		public DockableContent build() {
			return new DockableContent(
					identifier,
					dockableNode,
					title,
					tooltipText,
					dockableIconFactory,
					dockableMenuFactory,
					dragGroupMask,
					isClosable,
					dockableConsumer
			);
		}
	}
}
