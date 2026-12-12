package software.coley.bentofx.layout.container;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.Selector;
import javafx.geometry.Orientation;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.control.SplitPane;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Bento;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.event.DockEvent;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.search.SearchVisitor;
import software.coley.bentofx.util.BentoUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * A container that holds other containers as resizable children.
 *
 * @author Matt Coley
 */
public non-sealed class DockContainerBranch extends SplitPane implements DockContainer {
	private static final double DEFAULT_UNCOLLAPSED_RATIO = 0.3;
	private static final Selector DIVIDER_SELECTOR = Selector.createSelector(".split-pane-divider");

	private final ObservableList<DockContainer> childContainers = FXCollections.observableArrayList();
	private final ObservableList<DockContainer> childContainersView = FXCollections.unmodifiableObservableList(childContainers);
	private final Bento bento;
	private final String identifier;
	private @Nullable List<Runnable> queue;
	private @Nullable DockContainerBranch parent;
	private boolean pruneWhenEmpty = true;

	/**
	 * Creates a branch container.
	 *
	 * @param bento
	 * 		Parent bento instance.
	 * @param identifier
	 * 		This container's identifier.
	 */
	public DockContainerBranch(Bento bento, String identifier) {
		this.bento = bento;
		this.identifier = identifier;

		getStyleClass().addAll("bento", "container", "container-branch");
	}

	@Override
	public Bento getBento() {
		return bento;
	}

	@Nullable
	@Override
	public DockContainerBranch getParentContainer() {
		return parent;
	}

	@Override
	public void setParentContainer(DockContainerBranch parent) {
		DockContainerBranch priorParent = this.parent;
		this.parent = parent;
		bento.events().fire(new DockEvent.ContainerParentChanged(this, priorParent, parent));
	}

	@Override
	public void removeAsParentContainer(DockContainerBranch parent) {
		if (this.parent == parent) {
			DockContainerBranch priorParent = this.parent;
			this.parent = null;
			bento.events().fire(new DockEvent.ContainerParentChanged(this, priorParent, null));
		}
	}

	@Override
	public boolean visit(SearchVisitor visitor) {
		if (visitor.visitBranch(this))
			for (DockContainer container : childContainers)
				if (!container.visit(visitor))
					return false;
		return true;
	}

	/**
	 * @param containers
	 * 		Containers to add.
	 *
	 * @return {@code true} if one or more of the containers were added.
	 */
	public boolean addContainers(DockContainer... containers) {
		boolean changed = false;
		for (DockContainer container : containers)
			changed |= addContainer(container);
		return changed;
	}

	/**
	 * @param container
	 * 		Container to add.
	 *
	 * @return {@code true} when added.
	 */
	public boolean addContainer(DockContainer container) {
		return addContainer(childContainers.size(), container);
	}

	/**
	 * Adds the container as a child. If the container already exists as a child of another branch we steal it,
	 * and that branch is {@link DockContainer#prune() pruned} if it is no longer needed.
	 *
	 * @param index
	 * 		Index to add the container at.
	 * @param container
	 * 		Container to add.
	 *
	 * @return {@code true} when added. {@code false} if the index is out of bounds, or the container is already a child.
	 *
	 * @throws IllegalArgumentException
	 * 		When the container is this container, or one that contains this container.
	 */
	public boolean addContainer(int index, DockContainer container) {
		if (index < 0 || index > childContainers.size())
			return false;

		if (childContainers.contains(container))
			return false;

		requireNotEnclosing(container);
		DockContainerBranch previousParent = container.getParentContainer();
		if (previousParent != null)
			previousParent.detachContainer(container);

		childContainers.add(index, container);

		container.setParentContainer(this);
		getItems().add(index, container.asRegion());

		bento.events().fire(new DockEvent.ContainerChildAdded(this, container));

		// Prune the previous parent once the container has been moved, so the layout it is judged on is the final one.
		if (previousParent != null)
			bento.requestPrune(previousParent);
		return true;
	}

	/**
	 * Replaces a child with another container. If the replacement already exists as child of another branch we steal it,
	 * and that branch is {@link DockContainer#prune() pruned} if it is no longer needed.
	 *
	 * @param child
	 * 		A child container within this container.
	 * @param replacement
	 * 		A container to replace the existing child with.
	 *
	 * @return {@code true} when replaced. {@code false} if the child is not within this container,
	 * or the replacement already is.
	 *
	 * @throws IllegalArgumentException
	 * 		When the replacement is this container, or one that contains this container.
	 */
	public boolean replaceContainer(DockContainer child, DockContainer replacement) {
		if (!childContainers.contains(child) || childContainers.contains(replacement))
			return false;

		requireNotEnclosing(replacement);
		DockContainerBranch previousParent = replacement.getParentContainer();
		if (previousParent != null)
			previousParent.detachContainer(replacement);

		child.removeAsParentContainer(this);

		int i = childContainers.indexOf(child);
		childContainers.set(i, replacement);
		replacement.setParentContainer(this);

		double[] dividers = getDividerPositions(); // Cache existing divider positions
		getItems().set(i, replacement.asRegion());
		setDividerPositions(dividers); // Set dividers to prior positions (replace operation resets positions)

		bento.events().fire(new DockEvent.ContainerChildRemoved(this, child));
		bento.events().fire(new DockEvent.ContainerChildAdded(this, replacement));

		if (previousParent != null)
			bento.requestPrune(previousParent);
		return true;
	}

	/**
	 * @param child
	 * 		A child container within this container.
	 *
	 * @return {@code true} when removed.
	 */
	public boolean removeContainer(DockContainer child) {
		if (!detachContainer(child))
			return false;

		// Propagate scene graph simplification upwards.
		bento.requestPrune(this);
		return true;
	}

	/**
	 * Removes a child container, without pruning.
	 *
	 * @param child
	 * 		A child container within this container.
	 *
	 * @return {@code true} when removed.
	 */
	private boolean detachContainer(DockContainer child) {
		if (!childContainers.remove(child))
			return false;

		getItems().remove(child.asRegion());
		child.removeAsParentContainer(this);

		bento.events().fire(new DockEvent.ContainerChildRemoved(this, child));
		return true;
	}

	/**
	 * @param container
	 * 		Container to be placed within this container.
	 *
	 * @throws IllegalArgumentException
	 * 		When the container is this container, or one that contains this container.
	 */
	private void requireNotEnclosing(DockContainer container) {
		for (DockContainer enclosing = this; enclosing != null; enclosing = enclosing.getParentContainer())
			if (enclosing == container)
				throw new IllegalArgumentException("A container cannot be placed within itself: " + container);
	}

	/**
	 * Sets the size of a child container.
	 *
	 * @param child
	 * 		A child container within this container.
	 * @param size
	 * 		Size in pixels to set the child container width or height to <i>(Depending on {@link #getOrientation()})</i>
	 *
	 * @return {@code true} when updated. {@code false} when the child was not found, or the request was delayed.
	 *
	 * @see #getContainerSizePx(DockContainer)
	 */
	public boolean setContainerSizePx(DockContainer child, double size) {
		// If the container is collapsed, update the size it will take up when it becomes uncollapsed.
		// This is done immediately and not delayed, so that it is in place before any expand request.
		if (child instanceof DockContainerLeaf leaf && leaf.isCollapsed()) {
			leaf.setUncollapsedSize(size);
			return true;
		}

		return setContainerSize0(child, branch -> size, true);
	}

	/**
	 * Sets the size of a child container as a share of this container.
	 * Otherwise, the same as {@link #setContainerSizePx(DockContainer, double)}.
	 *
	 * @param child
	 * 		A child container within this container.
	 * @param percent
	 * 		Size as a fraction, {@code 0} to {@code 1}, of the total width/height of the container directly holding the child
	 * 		<i>(Depending on {@link #getOrientation()})</i>
	 *
	 * @return {@code true} when updated. {@code false} when the child was not found, or the request was delayed.
	 *
	 * @see #getContainerSizePercent(DockContainer)
	 */
	public boolean setContainerSizePercent(DockContainer child, double percent) {
		return setContainerSize0(child, branch -> percent * branch.getLength(), true);
	}

	/**
	 * @param child
	 * 		Container to set the size of.
	 * @param size
	 * 		Computes the size in pixels, given the branch that directly holds the child.
	 * @param remember
	 * 		{@code true} if a collapsed container should only remember the size, instead of being resized.
	 *
	 * @return {@code true} when updated.
	 */
	private boolean setContainerSize0(DockContainer child, ToDoubleFunction<DockContainerBranch> size, boolean remember) {
		// We rely on knowing the current layout sizes for this implementation, so we need to delegate
		// any requests to this method to later when the layout for this container and all children
		// has been computed. The size is computed at that later point as well, for the same reason.
		if (getScene() == null) {
			addQueue(() -> setContainerSize0(child, size, remember));
			return false;
		}

		int i = childContainers.indexOf(child);
		if (i < 0) {
			// Try and see if any child container has the given container and set its size.
			for (DockContainer childContainer : childContainers)
				if (childContainer instanceof DockContainerBranch childBranch && childBranch.setContainerSize0(child, size, remember))
					return true;
			return false;
		}

		// A request that was delayed may have been made before the child got collapsed.
		if (remember && child instanceof DockContainerLeaf leaf && leaf.isCollapsed()) {
			leaf.setUncollapsedSize(size.applyAsDouble(this));
			return true;
		}

		// When we set the size of the container we need to consider the divider as part of the size.
		// Dividers get set to positions by their center point. So if we have a 8px wide divider, that
		// is 4px that implicitly acts as padding to our container that we need to accommodate for.
		// The dividers are created by the split-pane skin, which does not exist until we are displayed.
		// If there are no dividers because we only have one child, then there is nothing for us to adjust.
		Node divider = getChildren().stream()
				.filter(DIVIDER_SELECTOR::applies)
				.findFirst().orElse(null);
		if (divider == null) {
			if (childContainers.size() > 1)
				addQueue(() -> setContainerSize0(child, size, remember));
			return false;
		}
		double dividerSize = getOrientation() == Orientation.VERTICAL ?
				divider.getLayoutBounds().getHeight() :
				divider.getLayoutBounds().getWidth();

		// Divider positions are a ratio of the whole length of this container. A container is bounded by the
		// dividers on each side, and the first/last containers by the edges of this container.
		// Where the edges are is measured from the start of this container, to the center of the divider.
		double length = getLength();
		double requestedSize = size.applyAsDouble(this);
		if (i < childContainers.size() - 1) {
			double leadingEdge = i == 0 ? -dividerSize / 2 : getDividerPositions()[i - 1] * length;
			double position = (leadingEdge + requestedSize + dividerSize) / length;
			setDividerPosition(i, Math.clamp(position, 0, 1));
		} else {
			double trailingEdge = length + dividerSize / 2;
			double position = (trailingEdge - requestedSize - dividerSize) / length;
			setDividerPosition(i - 1, Math.clamp(position, 0, 1));
		}
		return true;
	}

	/**
	 * @param child
	 * 		A child container within this container.
	 *
	 * @return Current size in pixels of the child container's width or height <i>(Depending on {@link #getOrientation()})</i>.
	 * {@link Double#NaN} if the child was not found, or the container has not been laid out yet.
	 *
	 * @see #setContainerSizePx(DockContainer, double)
	 */
	public double getContainerSizePx(DockContainer child) {
		DockContainerBranch owner = findOwner(child);
		if (owner == null || owner.getLength() <= 0)
			return Double.NaN;
		Region region = child.asRegion();
		return owner.getOrientation() == Orientation.HORIZONTAL ? region.getWidth() : region.getHeight();
	}

	/**
	 * @param child
	 * 		A child container within this container.
	 *
	 * @return Current size of the child container as a fraction, {@code 0} to {@code 1}, of the total width/height of
	 * the container directly holding it. {@link Double#NaN} if the child was not found, or the container has not been laid out yet.
	 *
	 * @see #setContainerSizePercent(DockContainer, double)
	 */
	public double getContainerSizePercent(DockContainer child) {
		DockContainerBranch owner = findOwner(child);
		return owner == null ? Double.NaN : getContainerSizePx(child) / owner.getLength();
	}

	/**
	 * @param child
	 * 		A container.
	 *
	 * @return This container if it directly holds the given child, or the nested container that does. {@code null} if not found.
	 */
	@Nullable
	private DockContainerBranch findOwner(DockContainer child) {
		if (childContainers.contains(child))
			return this;
		for (DockContainer childContainer : childContainers)
			if (childContainer instanceof DockContainerBranch childBranch) {
				DockContainerBranch owner = childBranch.findOwner(child);
				if (owner != null)
					return owner;
			}
		return null;
	}

	/**
	 * @return Length of this container along the axis of its {@link #getOrientation() orientation}.
	 */
	private double getLength() {
		return getOrientation() == Orientation.HORIZONTAL ? getWidth() : getHeight();
	}

	/**
	 * @param child
	 * 		A child container within this container.
	 *
	 * @return {@code true} if the child is resizable.
	 */
	public boolean isContainerResizable(DockContainer child) {
		// Get our direct children that are dividers.
		List<Node> dividers = getChildren().stream().filter(DIVIDER_SELECTOR::applies).toList();
		if (dividers.isEmpty())
			return true;

		// Get the divider to modify.
		Node divider;
		int i = childContainers.indexOf(child);
		if (i == 0 && childContainers.size() > 1) {
			// Child is first, get the first divider if one exists.
			divider = dividers.getFirst();
		} else if (i > 0 && i == childContainers.size() - 1) {
			// Child is last, get the last divider if one exists.
			divider = dividers.getLast();
		} else {
			// Not supported.
			return true;
		}

		// Check the divider state.
		return !divider.isDisable();
	}

	/**
	 * @param child
	 * 		A child container within this container.
	 * @param resizable
	 * 		Resizable state to apply to the child.
	 *
	 * @return {@code true} when updated.
	 */
	public boolean setContainerResizable(DockContainer child, boolean resizable) {
		// We rely on the split-pane skin having laid out the divders for this implementation, so we need to delegate
		// any requests to this method to later when the layout for this container and all children
		// has been computed.
		if (getScene() == null) {
			addQueue(() -> setContainerResizable(child, resizable));
			return false;
		}

		// Get our direct children that are dividers.
		List<Node> dividers = getChildren().stream().filter(DIVIDER_SELECTOR::applies).toList();
		if (dividers.isEmpty())
			return false;

		// Get the divider to modify.
		Node divider;
		int i = childContainers.indexOf(child);
		if (i == 0 && childContainers.size() > 1) {
			// Child is first, get the first divider if one exists.
			divider = dividers.getFirst();
		} else if (i > 0 && i == childContainers.size() - 1) {
			// Child is last, get the last divider if one exists.
			divider = dividers.getLast();
		} else {
			// Not supported.
			return false;
		}

		// Disable/enable the divider
		divider.setDisable(!resizable);
		return true;
	}

	/**
	 * @param child
	 * 		A child container within this container.
	 *
	 * @return {@code true} if the child is collapsed.
	 */
	public boolean isContainerCollapsed(DockContainer child) {
		return child instanceof DockContainerLeaf leaf && leaf.isCollapsed();
	}

	/**
	 * @param child
	 * 		A child container within this container.
	 * @param collapse
	 * 		Collapsed state to apply to the child.
	 *
	 * @return {@code true} when updated.
	 */
	public boolean setContainerCollapsed(DockContainerLeaf child, boolean collapse) {
		// Skip if there is nothing to branch between. If there is only one child collapsing makes no sense
		// as the same layout space will still be occupied by the leaf, but the leaf display will be hidden.
		// Collapsing can only occur if there is a splitter between two or more child containers.
		if (collapse && childContainers.size() <= 1)
			return false;

		// Skip if we don't have the given child as the first or last entry.
		int i = childContainers.indexOf(child);
		if (i < 0 || (i != 0 && i != childContainers.size() - 1))
			return false;

		// Skip if the child already has the given collapsed state.
		boolean isCollapsed = child.isCollapsed();
		if (isCollapsed == collapse)
			return false;

		// Skip if this split-pane orientation is not compatible with the tabbed layout side.
		Orientation orientation = orientationProperty().get();
		Side childSide = child.getSide();
		if (childSide == null)
			return false;
		if (orientation == Orientation.HORIZONTAL && (childSide == Side.TOP || childSide == Side.BOTTOM))
			return false;
		if (orientation == Orientation.VERTICAL && (childSide == Side.LEFT || childSide == Side.RIGHT))
			return false;

		// Skip if this would steal the divider away from some adjacent collapsed destination space.
		if (i > 0 && childContainers.get(i - 1) instanceof DockContainerLeaf adjacentChild && adjacentChild.isCollapsed())
			return false;
		if (i <= childContainers.size() - 2 && childContainers.get(i + 1) instanceof DockContainerLeaf adjacentChild && adjacentChild.isCollapsed())
			return false;

		// Toggle collapse state and update the dimensions of the child to only show the headers.
		if (collapse) {
			child.setCollapsedState(true);
			setContainerSize0(child, branch -> child.getCollapsedSize(), false);
			setContainerResizable(child, false);
		} else {
			// The remembered size is cleared by the state change, so read it first.
			double originalSize = child.getUncollapsedSize();
			child.setCollapsedState(false);
			setContainerSize0(child, branch -> Double.isNaN(originalSize) ? branch.getLength() * DEFAULT_UNCOLLAPSED_RATIO : originalSize, false);
			setContainerResizable(child, true);
		}
		return true;
	}

	/**
	 * @return Unmodifiable list of containers within this container.
	 */
	public ObservableList<DockContainer> getChildContainers() {
		return childContainersView;
	}

	@Override
	public List<Dockable> getDockables() {
		return childContainers.stream()
				.flatMap(c -> c.getDockables().stream())
				.toList();
	}

	@Override
	public boolean addDockable(Dockable dockable) {
		for (DockContainer container : childContainers)
			if (container.addDockable(dockable))
				return true;
		return false;
	}

	@Override
	public boolean addDockable(int index, Dockable dockable) {
		// Calling the indexed add on the branch container is probably a bad idea.
		for (DockContainer container : childContainers)
			if (container.addDockable(index, dockable))
				return true;
		return false;
	}

	@Override
	public boolean removeDockable(Dockable dockable) {
		// The child container prunes itself when appropriate.
		for (DockContainer container : childContainers)
			if (container.removeDockable(dockable))
				return true;

		return false;
	}

	@Override
	public boolean closeDockable(Dockable dockable) {
		// The child container prunes itself when appropriate.
		for (DockContainer container : childContainers)
			if (container.closeDockable(dockable))
				return true;

		return false;
	}

	@Override
	public boolean forceCloseDockable(Dockable dockable) {
		// The child container prunes itself when appropriate.
		for (DockContainer container : childContainers)
			if (container.forceCloseDockable(dockable))
				return true;

		return false;
	}

	@Override
	public boolean prune() {
		if (!doPruneWhenEmpty())
			return false;
		if (childContainers.isEmpty())
			return removeFromParent();
		if (childContainers.size() == 1 && parent != null)
			return parent.replaceContainer(this, childContainers.getFirst());
		return false;
	}

	@Override
	public boolean doPruneWhenEmpty() {
		return pruneWhenEmpty;
	}

	@Override
	public void setPruneWhenEmpty(boolean pruneWhenEmpty) {
		this.pruneWhenEmpty = pruneWhenEmpty;
	}

	@Override
	public String getIdentifier() {
		return identifier;
	}

	@Override
	protected void layoutChildren() {
		super.layoutChildren();

		if (queue != null) {
			// Actions may queue more actions, those wait for the next layout.
			List<Runnable> pending = queue;
			queue = null;
			pending.forEach(Runnable::run);
		}
	}

	private void addQueue(Runnable action) {
		// Gee, two layers of indirection?
		// Yes. I know this is stupid, but it delays registering the actions to a point
		// later where the reliance on the current layout is actually correct and not
		// some half-way "its laid out but not properly yet" state.
		BentoUtils.scheduleWhenShown(this, b -> {
			if (queue == null)
				queue = new ArrayList<>();
			queue.add(action);
		});
	}

	@Override
	public String toString() {
		return "Container-Branch:" + getIdentifier();
	}
}
