package software.coley.bentofx.persistence;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Index of the live layout, keyed by unique identifiers.
 *
 * @author Matt Coley
 */
public final class LiveIndex {
	private final Map<String, DockContainer> containers = new HashMap<>();
	private final Map<String, Dockable> dockables = new LinkedHashMap<>();

	private LiveIndex() {}

	/**
	 * @param roots
	 * 		Roots of the layout.
	 * @param action
	 * 		What the index is for, as it should be said in the message of a failure: "saved", or "restored".
	 *
	 * @return Index of everything in the roots.
	 *
	 * @throws LayoutPersistenceException
	 * 		When an identifier is used more than once.
	 * 		Every clash is listed, with what owns each of them.
	 */
	public static LiveIndex of(Collection<DockContainerRootBranch> roots, String action) throws LayoutPersistenceException {
		LiveIndex index = new LiveIndex();

		Map<String, List<String>> owners = new LinkedHashMap<>();
		for (DockContainerRootBranch root : roots)
			index.add(root, "root", owners);

		String clashes = owners.entrySet().stream()
				.filter(e -> e.getValue().size() > 1)
				.map(e -> "'" + e.getKey() + "' is used by " + String.join(", ", e.getValue()))
				.collect(Collectors.joining("; "));
		if (!clashes.isEmpty())
			throw new LayoutPersistenceException("The layout cannot be " + action + ", since identifiers must be unique: " + clashes);

		return index;
	}

	/**
	 * Adds a container and its children to the index.
	 *
	 * @param container
	 * 		Container to add.
	 * @param kind
	 * 		What kind of container this is, for the message of a failure.
	 * @param owners
	 * 		Map of identifiers to what owns them, for the message of a failure.
	 */
	private void add(DockContainer container, String kind, Map<String, List<String>> owners) {
		containers.put(container.getIdentifier(), container);
		owners.computeIfAbsent(container.getIdentifier(), k -> new ArrayList<>()).add("a " + kind);
		switch (container) {
			case DockContainerBranch branch -> branch.getChildContainers().forEach(c ->
					add(c, c instanceof DockContainerBranch ? "branch" : "leaf", owners));
			case DockContainerLeaf leaf -> leaf.getDockables().forEach(d -> {
				dockables.put(d.getIdentifier(), d);
				owners.computeIfAbsent(d.getIdentifier(), k -> new ArrayList<>())
						.add("a dockable in the leaf '" + leaf.getIdentifier() + "'");
			});
		}
	}

	/**
	 * @param id
	 * 		The identifier of the container to get.
	 *
	 * @return The container with the identifier, or {@code null} if there is none.
	 */
	public @Nullable DockContainer container(String id) {
		return containers.get(id);
	}

	/**
	 * @return All dockables in the index, in the order they were met walking the roots.
	 */
	public Collection<Dockable> dockables() {
		return dockables.values();
	}

	/**
	 * @param id
	 * 		The identifier of the dockable to get.
	 *
	 * @return The dockable with the identifier, or {@code null} if there is none.
	 */
	public @Nullable Dockable dockable(String id) {
		return dockables.get(id);
	}
}
