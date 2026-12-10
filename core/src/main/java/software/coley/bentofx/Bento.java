package software.coley.bentofx;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import software.coley.bentofx.building.ControlsBuilding;
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.building.PlaceholderBuilding;
import software.coley.bentofx.building.StageBuilding;
import software.coley.bentofx.control.DragDropStage;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.dockable.DockableClickBehavior;
import software.coley.bentofx.dockable.DockableDragDropBehavior;
import software.coley.bentofx.event.DockEvent;
import software.coley.bentofx.event.EventBus;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.search.SearchHandler;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Top level controller for docking operations.
 *
 * @author Matt Coley
 */
public class Bento implements Identifiable {
	private final String identifier;
	private final ObservableList<DockContainerRootBranch> rootContainers = FXCollections.observableArrayList();
	private final ObservableList<DockContainerRootBranch> rootContainersView = FXCollections.unmodifiableObservableList(rootContainers);
	private final EventBus eventBus = newEventBus();
	private final SearchHandler searchHandler = newSearchHandler();
	private final StageBuilding stageBuilding = newStageBuilding();
	private final ControlsBuilding controlsBuilding = newControlsBuilding();
	private final DockBuilding dockBuilding = newDockBuilding();
	private final PlaceholderBuilding placeholderBuilding = newPlaceholderBuilding();
	private final DockableDragDropBehavior dragDropBehavior = newDragDropBehavior();
	private final DockableClickBehavior clickBehavior = newClickBehavior();
	private final Set<DockContainer> deferredPrunes = new LinkedHashSet<>();
	private int pruningSuspensions;

	/**
	 * Creates a {@code Bento} with a generated identifier.
	 */
	public Bento() {
		identifier = DockBuilding.uid("cbento");
	}

	/**
	 * Creates a {@code Bento} with the given identifier.
	 *
	 * @param identifier
	 * 		This bento's identifier.
	 */
	public Bento(final String identifier) {
		Objects.requireNonNull(identifier, "identifier");
		this.identifier = identifier;
	}

	protected EventBus newEventBus() {
		return new EventBus();
	}

	protected SearchHandler newSearchHandler() {
		return new SearchHandler(this);
	}

	protected StageBuilding newStageBuilding() {
		return new StageBuilding(this);
	}

	protected ControlsBuilding newControlsBuilding() {
		return new ControlsBuilding();
	}

	protected DockBuilding newDockBuilding() {
		return new DockBuilding(this);
	}

	protected PlaceholderBuilding newPlaceholderBuilding() {
		return new PlaceholderBuilding();
	}

	protected DockableDragDropBehavior newDragDropBehavior() {
		return new DockableDragDropBehavior() {};
	}

	protected DockableClickBehavior newClickBehavior() {
		return new DockableClickBehavior() {};
	}

	/**
	 * @return Bus for handling event firing and event listeners.
	 */
	public EventBus events() {
		return eventBus;
	}

	/**
	 * @return Search operations.
	 */
	public SearchHandler search() {
		return searchHandler;
	}

	/**
	 * @return Builders for {@link DragDropStage}.
	 */
	public StageBuilding stageBuilding() {
		return stageBuilding;
	}

	/**
	 * @return Builders for various bento UI controls.
	 */
	public ControlsBuilding controlsBuilding() {
		return controlsBuilding;
	}

	/**
	 * @return Builders for {@link DockContainer} and {@link Dockable}.
	 */
	public DockBuilding dockBuilding() {
		return dockBuilding;
	}

	/**
	 * @return Builders for placeholder content.
	 */
	public PlaceholderBuilding placeholderBuilding() {
		return placeholderBuilding;
	}

	/**
	 * @return Behavior implementation for drag-drop operations.
	 */
	public DockableDragDropBehavior getDragDropBehavior() {
		return dragDropBehavior;
	}

	/**
	 * @return Behavior implementation for click operations.
	 */
	public DockableClickBehavior getClickBehavior() {
		return clickBehavior;
	}

	/**
	 * @return List of tracked root contents.
	 *
	 * @see #registerRoot(DockContainerRootBranch)
	 * @see #unregisterRoot(DockContainerRootBranch)
	 */
	public ObservableList<DockContainerRootBranch> getRootContainers() {
		return rootContainersView;
	}

	/**
	 * @param container
	 * 		Root container to register.
	 *
	 * @return {@code true} when registered.
	 */
	public boolean registerRoot(DockContainerRootBranch container) {
		if (!rootContainers.contains(container)) {
			rootContainers.add(container);
			eventBus.fire(new DockEvent.RootContainerAdded(container));
			return true;
		}
		return false;
	}

	/**
	 * @param container
	 * 		Root container to unregister.
	 *
	 * @return {@code true} when unregistered.
	 */
	public boolean unregisterRoot(DockContainerRootBranch container) {
		if (rootContainers.remove(container)) {
			eventBus.fire(new DockEvent.RootContainerRemoved(container));
			return true;
		}
		return false;
	}

	/**
	 * Runs the given action with the pruning of containers temporarily suspended.
	 * <p>
	 * Normally, a container is {@link DockContainer#prune() pruned} as soon as it is no longer needed. For example,
	 * a leaf is removed when its last dockable is. When making a series of changes that move things around, this
	 * would restructure the layout part way through, or close a window that is about to be given new content.
	 * Within the action nothing is pruned. Once the action completes, each container that would have been
	 * pruned is checked again, and pruned only if it is still no longer needed.
	 * <p>
	 * Calls can be nested, containers are pruned once the outermost action completes.
	 *
	 * @param action
	 * 		Action making changes to the layout.
	 */
	public void suspendPruning(Runnable action) {
		pruningSuspensions++;
		try {
			action.run();
		} finally {
			if (--pruningSuspensions == 0) {
				// Pruning one container can prune others, so work from a copy.
				List<DockContainer> pending = List.copyOf(deferredPrunes);
				deferredPrunes.clear();
				pending.forEach(DockContainer::prune);
			}
		}
	}

	/**
	 * Called by containers when they may no longer be needed.
	 * This {@link DockContainer#prune() prunes} the container,
	 * unless pruning is {@link #suspendPruning(Runnable) suspended}.
	 *
	 * @param container
	 * 		Container that may no longer be needed.
	 */
	public void requestPrune(DockContainer container) {
		if (pruningSuspensions > 0)
			deferredPrunes.add(container);
		else
			container.prune();
	}

	/**
	 * @return The identifier specified when creating this {@code Bento}. Not guaranteed to be unique.
	 */
	@Override
	public String getIdentifier() {
		return identifier;
	}
}
