package software.coley.bentofx.persistence;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.SplitPane;
import javafx.stage.Window;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Bento;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.ChildData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.FormatVersion;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.model.RootData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Reads the layout of a {@link Bento} into a {@link LayoutSnapshot}.
 *
 * @author Matt Coley
 */
public final class LayoutCapture {
	private final PersistenceHooks hooks;
	private final WindowStates windowStates;

	private LayoutCapture(PersistenceHooks hooks, WindowStates windowStates) {
		this.hooks = hooks;
		this.windowStates = windowStates;
	}

	/**
	 * @param bento
	 * 		Instance to read the layout of.
	 * @param hooks
	 * 		Hooks to let the application add its own data.
	 * @param windowStates
	 * 		Source of the state of the windows the roots are in.
	 *
	 * @return Snapshot of the roots registered with the instance.
	 *
	 * @throws LayoutPersistenceException
	 * 		When an identifier is used more than once, or a hook fails.
	 * @throws IllegalStateException
	 * 		When not called on the JavaFX application thread.
	 */
	public static LayoutSnapshot capture(Bento bento, PersistenceHooks hooks, WindowStates windowStates) throws LayoutPersistenceException {
		if (!Platform.isFxApplicationThread())
			throw new IllegalStateException("The layout must be read on the JavaFX application thread");

		List<DockContainerRootBranch> roots = bento.getRootContainers().stream()
				.sorted(Comparator.comparing(DockContainerRootBranch::getIdentifier))
				.toList();
		requireUniqueIdentifiers(roots);

		LayoutCapture capture = new LayoutCapture(hooks, windowStates);
		List<RootData> rootData = new ArrayList<>();
		for (DockContainerRootBranch root : roots)
			rootData.add(capture.root(root));
		return new LayoutSnapshot(FormatVersion.CURRENT, rootData);
	}

	/**
	 * @param root
	 * 		Root to read.
	 *
	 * @return Snapshot of the root.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private RootData root(DockContainerRootBranch root) throws LayoutPersistenceException {
		Scene scene = root.getScene();
		Window window = scene == null ? null : scene.getWindow();
		return new RootData(branch(root, null), window == null ? null : windowStates.capture(window));
	}

	/**
	 * @param branch
	 * 		Branch to read, which can be a root.
	 * @param parent
	 * 		Branch holding it, or {@code null} for a root.
	 */
	private BranchData branch(DockContainerBranch branch, @Nullable DockContainerBranch parent) throws LayoutPersistenceException {
		List<ChildData> children = new ArrayList<>();
		for (DockContainer child : branch.getChildContainers())
			children.add(child(child, branch));

		double[] dividers = branch.getDividerPositions();
		List<Double> dividerPositions = new ArrayList<>(dividers.length);
		for (double divider : dividers)
			dividerPositions.add(divider);

		Attributes attributes = attributes(branch.getIdentifier(), "container", out -> hooks.saveContainer(branch, out));
		return new BranchData(branch.getIdentifier(), branch.getOrientation(), dividerPositions, children,
				branch.doPruneWhenEmpty(), resizableWithParent(branch, parent), sizePx(branch, parent), attributes);
	}

	/**
	 * @param child
	 * 		Child to read.
	 * @param parent
	 * 		Branch holding the child.
	 *
	 * @return Snapshot of the child.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private ChildData child(DockContainer child, DockContainerBranch parent) throws LayoutPersistenceException {
		return switch (child) {
			case DockContainerBranch branch -> branch(branch, parent);
			case DockContainerLeaf leaf -> leaf(leaf, parent);
		};
	}

	/**
	 * @param leaf
	 * 		Leaf to read.
	 * @param parent
	 * 		Branch holding the leaf.
	 *
	 * @return Snapshot of the leaf.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private LeafData leaf(DockContainerLeaf leaf, DockContainerBranch parent) throws LayoutPersistenceException {
		List<DockableData> dockables = new ArrayList<>();
		for (Dockable dockable : leaf.getDockables())
			dockables.add(dockable(dockable));

		Dockable selected = leaf.getSelectedDockable();
		double uncollapsedSize = leaf.getUncollapsedSize();
		Attributes attributes = attributes(leaf.getIdentifier(), "container", out -> hooks.saveContainer(leaf, out));

		return new LeafData(leaf.getIdentifier(), leaf.getSide(), leaf.isCollapsed(),
				// Not known until the leaf has been laid out.
				Double.isNaN(uncollapsedSize) ? null : uncollapsedSize,
				selected == null ? null : selected.getIdentifier(),
				// The property is what was configured. isCanSplit() also asks whether the leaf has a parent.
				leaf.canSplitProperty().get(),
				dockables, leaf.doPruneWhenEmpty(), resizableWithParent(leaf, parent), sizePx(leaf, parent), attributes);
	}

	/**
	 * @param dockable
	 * 		Dockable to read.
	 *
	 * @return Snapshot of the dockable.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private DockableData dockable(Dockable dockable) throws LayoutPersistenceException {
		Attributes attributes = attributes(dockable.getIdentifier(), "dockable", out -> hooks.saveDockable(dockable, out));
		return new DockableData(dockable.getIdentifier(), dockable.getTitle(), dockable.getDragGroupMask(),
				dockable.isClosable(), dockable.isCanBeDragged(), dockable.isCanBeDroppedToNewWindow(), attributes);
	}

	/**
	 * @param child
	 * 		Container to check.
	 * @param parent
	 * 		Branch holding the child, or {@code null} for a root.
	 *
	 * @return Whether the container is resized along with its parent, or {@code null} to leave the live value alone.
	 */
	private static @Nullable Boolean resizableWithParent(DockContainer child, @Nullable DockContainerBranch parent) {
		return parent == null ? null : SplitPane.isResizableWithParent(child.asRegion());
	}

	/**
	 * @param child
	 * 		Container to check.
	 * @param parent
	 * 		Branch holding the child, or {@code null} for a root.
	 *
	 * @return Size in pixels of a child that is not resized with its parent, or {@code null} when it is,
	 * or it is not known because nothing has been laid out yet.
	 */
	private static @Nullable Double sizePx(DockContainer child, @Nullable DockContainerBranch parent) {
		if (parent == null || SplitPane.isResizableWithParent(child.asRegion()))
			return null;
		double size = parent.getContainerSizePx(child);
		return size > 0 ? size : null;
	}

	/**
	 * @param id
	 * 		Identifier of the element being saved.
	 * @param kind
	 * 		Kind of element being saved, for error messages.
	 * @param hook
	 * 		Hook to call to let the application add its own data.
	 *
	 * @return Attributes added by the application.
	 *
	 * @throws LayoutPersistenceException
	 * 		When a hook fails.
	 */
	private static Attributes attributes(String id, String kind, Consumer<Attributes.Builder> hook) throws LayoutPersistenceException {
		Attributes.Builder builder = Attributes.builder();
		try {
			hook.accept(builder);
		} catch (RuntimeException e) {
			throw new LayoutPersistenceException("Saving the " + kind + " '" + id + "' failed in a hook: " + e, e);
		}
		return builder.build();
	}

	/**
	 * @param roots
	 * 		Roots to check.
	 *
	 * @throws LayoutPersistenceException
	 * 		When an identifier is used more than once.
	 */
	private static void requireUniqueIdentifiers(List<DockContainerRootBranch> roots) throws LayoutPersistenceException {
		Map<String, List<String>> owners = new LinkedHashMap<>();
		for (DockContainerRootBranch root : roots)
			collectOwners(root, "root", owners);

		String clashes = owners.entrySet().stream()
				.filter(e -> e.getValue().size() > 1)
				.map(e -> "'" + e.getKey() + "' is used by " + String.join(", ", e.getValue()))
				.collect(Collectors.joining("; "));
		if (!clashes.isEmpty())
			throw new LayoutPersistenceException("The layout cannot be saved, since identifiers must be unique: " + clashes);
	}

	/**
	 * @param container
	 * 		Container to collect identifiers from.
	 * @param kind
	 * 		Kind of container, for error messages.
	 * @param owners
	 * 		Map of identifiers to the kinds of containers that hold them.
	 */
	private static void collectOwners(DockContainer container, String kind, Map<String, List<String>> owners) {
		owners.computeIfAbsent(container.getIdentifier(), k -> new ArrayList<>()).add("a " + kind);
		switch (container) {
			case DockContainerBranch branch -> branch.getChildContainers().
					forEach(c -> collectOwners(c, c instanceof DockContainerBranch ? "branch" : "leaf", owners));
			case DockContainerLeaf leaf -> leaf.getDockables()
					.forEach(d -> owners.computeIfAbsent(d.getIdentifier(),
							k -> new ArrayList<>()).add("a dockable in the leaf '" + leaf.getIdentifier() + "'"));
		}
	}
}
