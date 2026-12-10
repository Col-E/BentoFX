package software.coley.bentofx.dockable;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableMap;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Bento;
import software.coley.bentofx.BentoBacked;
import software.coley.bentofx.Identifiable;
import software.coley.bentofx.event.DockEvent;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.path.DockablePath;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Outline of some item to display.
 *
 * @author Matt Coley
 */
public class Dockable implements BentoBacked, Identifiable {
	private final Bento bento;
	private final String identifier;
	private @Nullable StringProperty title;
	private @Nullable ObjectProperty<Tooltip> tooltip;
	private @Nullable ObjectProperty<DockableIconFactory> iconFactory;
	private @Nullable ObjectProperty<DockableMenuFactory> contextMenuFactory;
	private @Nullable ObjectProperty<Node> node;
	private @Nullable ObjectProperty<DockContainerLeaf> container;
	private @Nullable IntegerProperty dragGroupMask;
	private @Nullable BooleanProperty closable;
	private @Nullable BooleanProperty canBeDragged;
	private @Nullable BooleanProperty canBeDroppedToNewWindow;
	private @Nullable List<DockableCloseListener> closeListeners;
	private @Nullable ObservableMap<Object, Object> properties;

	/**
	 * Creates a dockable.
	 *
	 * @param bento
	 * 		Parent bento instance.
	 * @param identifier
	 * 		This dockable's identifier.
	 */
	public Dockable(Bento bento, String identifier) {
		this.bento = bento;
		this.identifier = identifier;
	}

	/**
	 * Invoke all {@link DockableCloseListener} registered against this dockable.
	 */
	public void fireCloseListeners() {
		if (closeListeners != null) {
			DockablePath path = getPath();
			if (path == null)
				return;
			for (DockableCloseListener listener : closeListeners)
				listener.onClose(path, this);

			// Clear so that any repeated calls do not re-trigger listeners.
			closeListeners = null;
		}
	}

	/**
	 * Runs the given action with this dockable's parent container, if one exists.
	 *
	 * @param consumer
	 * 		Action to run in the parent container, if one exists.
	 */
	public void inContainer(Consumer<DockContainerLeaf> consumer) {
		DockContainerLeaf container = getContainer();
		if (container != null)
			consumer.accept(container);
	}

	/**
	 * Runs the given action with this dockable and its parent container, if one exists.
	 *
	 * @param consumer
	 * 		Action to run in the parent container, if one exists.
	 */
	public void inContainer(BiConsumer<DockContainerLeaf, Dockable> consumer) {
		DockContainerLeaf container = getContainer();
		if (container != null)
			consumer.accept(container, this);
	}

	/**
	 * @return Path to this dockable in the current bento instance.
	 * {@code null} if this dockable has no {@link #getContainer() parent container}.
	 */
	@Nullable
	public DockablePath getPath() {
		DockContainerLeaf parent = getContainer();
		if (parent == null)
			return null;
		return parent.getPath().withChild(this);
	}

	@Override
	public Bento getBento() {
		return bento;
	}

	@Override
	public String getIdentifier() {
		return identifier;
	}

	/**
	 * @return Current title.
	 */
	public String getTitle() {
		if (title == null)
			return "";
		return title.get();
	}

	/**
	 * @return Title property.
	 */
	public StringProperty titleProperty() {
		if (title == null)
			title = new SimpleStringProperty("");
		return title;
	}

	/**
	 * Sets the title.
	 *
	 * @param title
	 * 		New title.
	 */
	public void setTitle(@Nullable String title) {
		titleProperty().set(Objects.requireNonNullElse(title, ""));
	}

	/**
	 * @return Current tooltip.
	 */
	@Nullable
	public Tooltip getTooltip() {
		if (tooltip == null)
			return null;
		return tooltip.get();
	}

	/**
	 * @return Tooltip property.
	 */
	public ObjectProperty<Tooltip> tooltipProperty() {
		if (tooltip == null)
			tooltip = new SimpleObjectProperty<>();
		return tooltip;
	}

	/**
	 * Sets the tooltip.
	 *
	 * @param tooltip
	 * 		New tooltip.
	 */
	public void setTooltip(@Nullable Tooltip tooltip) {
		tooltipProperty().set(tooltip);
	}

	/**
	 * @return Current icon factory.
	 */
	@Nullable
	public DockableIconFactory getIconFactory() {
		if (iconFactory == null)
			return null;
		return iconFactory.get();
	}

	/**
	 * @return Icon factory property.
	 */
	public ObjectProperty<DockableIconFactory> iconFactoryProperty() {
		if (iconFactory == null) iconFactory = new SimpleObjectProperty<>();
		return iconFactory;
	}

	/**
	 * Sets the icon factory.
	 *
	 * @param iconFactory
	 * 		New icon factory.
	 */
	public void setIconFactory(@Nullable DockableIconFactory iconFactory) {
		iconFactoryProperty().set(iconFactory);
	}

	/**
	 * @return Current context menu factory.
	 */
	@Nullable
	public DockableMenuFactory getContextMenuFactory() {
		if (contextMenuFactory == null)
			return null;
		return contextMenuFactory.get();
	}

	/**
	 * @return Context menu factory property.
	 */
	public ObjectProperty<DockableMenuFactory> contextMenuFactoryProperty() {
		if (contextMenuFactory == null)
			contextMenuFactory = new SimpleObjectProperty<>();
		return contextMenuFactory;
	}

	/**
	 * Sets the context menu factory.
	 *
	 * @param contextMenuFactory
	 * 		New context menu factory.
	 */
	public void setContextMenuFactory(@Nullable DockableMenuFactory contextMenuFactory) {
		contextMenuFactoryProperty().set(contextMenuFactory);
	}

	/**
	 * @return Current node to display when this dockable is selected.
	 */
	@Nullable
	public Node getNode() {
		if (node == null)
			return null;
		return node.get();
	}

	/**
	 * @return Node to display when this dockable is selected.
	 */
	public ObjectProperty<Node> nodeProperty() {
		if (node == null)
			node = new SimpleObjectProperty<>();
		return node;
	}

	/**
	 * Sets the node to display when this dockable is selected.
	 *
	 * @param node
	 * 		New node to display when this dockable is selected.
	 */
	public void setNode(@Nullable Node node) {
		nodeProperty().set(node);
	}

	/**
	 * @return Current parent container.
	 */
	@Nullable
	public DockContainerLeaf getContainer() {
		if (container == null)
			return null;
		return container.get();
	}

	/**
	 * @return Parent container property.
	 */
	public ObjectProperty<DockContainerLeaf> containerProperty() {
		if (container == null)
			container = new SimpleObjectProperty<>();
		return container;
	}

	/**
	 * Sets the parent container.
	 *
	 * @param container
	 * 		New parent container.
	 */
	public void setContainer(@Nullable DockContainerLeaf container) {
		DockContainerLeaf priorParent = getContainer();
		containerProperty().set(container);
		bento.events().fire(new DockEvent.DockableParentChanged(this, priorParent, container));
	}

	/**
	 * @return Current drag group mask.
	 */
	public int getDragGroupMask() {
		if (dragGroupMask == null)
			return 0;
		return dragGroupMask.get();
	}

	/**
	 * @return Drag group mask property.
	 */
	public IntegerProperty dragGroupMaskProperty() {
		if (dragGroupMask == null)
			dragGroupMask = new SimpleIntegerProperty();
		return dragGroupMask;
	}

	/**
	 * Sets the drag group mask.
	 *
	 * @param dragGroupMask
	 * 		New drag group mask.
	 */
	public void setDragGroupMask(int dragGroupMask) {
		dragGroupMaskProperty().set(dragGroupMask);
	}

	/**
	 * @return {@code true} if this dockable is closable. {@code false} if not closable.
	 */
	public boolean isClosable() {
		if (closable == null)
			return true;
		return closable.get();
	}

	/**
	 * @return Closable property.
	 */
	public BooleanProperty closableProperty() {
		if (closable == null)
			closable = new SimpleBooleanProperty(true);
		return closable;
	}

	/**
	 * Sets whether this dockable is closable.
	 *
	 * @param closable
	 *        {@code true} to make this dockable closable. {@code false} to disable closure.
	 */
	public void setClosable(boolean closable) {
		closableProperty().set(closable);
	}

	/**
	 * @return {@code true} if this dockable can be dragged. {@code false} if not draggable.
	 */
	public boolean isCanBeDragged() {
		if (canBeDragged == null)
			return true;
		return canBeDragged.get();
	}

	/**
	 * @return Draggable property.
	 */
	public BooleanProperty canBeDraggedProperty() {
		if (canBeDragged == null)
			canBeDragged = new SimpleBooleanProperty(true);
		return canBeDragged;
	}

	/**
	 * Sets whether this dockable can be dragged.
	 *
	 * @param canBeDragged
	 *        {@code true} to make this dockable draggable. {@code false} to make it not draggable.
	 */
	public void setCanBeDragged(boolean canBeDragged) {
		canBeDraggedProperty().set(canBeDragged);
	}

	/**
	 * @return {@code true} if this dockable can be drag-dropped to a new window. {@code false} to limit to cross-container dragging.
	 */
	public boolean isCanBeDroppedToNewWindow() {
		if (canBeDroppedToNewWindow == null)
			return true;
		return canBeDroppedToNewWindow.get();
	}

	/**
	 * @return Window droppable property.
	 */
	public BooleanProperty canBeDroppedToNewWindowProperty() {
		if (canBeDroppedToNewWindow == null)
			canBeDroppedToNewWindow = new SimpleBooleanProperty(true);
		return canBeDroppedToNewWindow;
	}

	/**
	 * Sets whether this dockable can be drag-dropped to a new window.
	 *
	 * @param canBeDroppedToNewWindow
	 *        {@code true} to allow this dockable to be drag-dropped to a new window. {@code false} to limit to cross-container dragging.
	 */
	public void setCanBeDroppedToNewWindow(boolean canBeDroppedToNewWindow) {
		canBeDroppedToNewWindowProperty().set(canBeDroppedToNewWindow);
	}

	/**
	 * Adds a listener that fires when this dockable is closed.
	 *
	 * @param listener
	 * 		Listener to add.
	 */
	public void addCloseListener(DockableCloseListener listener) {
		if (closeListeners == null)
			closeListeners = new ArrayList<>();
		closeListeners.add(listener);
	}

	/**
	 * Removes an existing close listener.
	 *
	 * @param listener
	 * 		Listener to remove.
	 */
	public void removeCloseListener(DockableCloseListener listener) {
		if (closeListeners != null)
			closeListeners.remove(listener);
	}

	/**
	 * @return {@code true} if this dockable has any {@link #getProperties() application-defined properties}. {@code false} if not.
	 */
	public boolean hasProperties() {
		return properties != null && !properties.isEmpty();
	}

	/**
	 * Like {@link Node#getProperties()}, this is a place for anything that needs to be associated with the dockable,
	 * but that is not otherwise a part of it. This is intended for application developers to store arbitrary data,
	 * and not for BentoFX itself.
	 *
	 * @return Map of arbitrary properties.
	 */
	public ObservableMap<Object, Object> getProperties() {
		if (properties == null)
			properties = FXCollections.observableHashMap();
		return properties;
	}

	@Override
	public String toString() {
		return title != null ? getTitle() : getIdentifier();
	}
}
