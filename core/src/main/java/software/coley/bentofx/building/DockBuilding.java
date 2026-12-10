package software.coley.bentofx.building;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Bento;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.layout.DockContainer;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.layout.container.DockContainerRootBranch;

import java.util.Random;
import java.util.function.Consumer;

/**
 * Builders for {@link DockContainer} and {@link Dockable} instances.
 *
 * @author Matt Coley
 */
public class DockBuilding {
	private static final Random RANDOM = new Random();
	private final Bento bento;
	private @Nullable Consumer<DockContainerBranch> branchInitializer;
	private @Nullable Consumer<DockContainerLeaf> leafInitializer;

	/**
	 * Creates a builder for the given bento instance.
	 *
	 * @param bento
	 * 		Parent bento instance.
	 */
	public DockBuilding(Bento bento) {
		this.bento = bento;
	}

	/**
	 * @return New dockable.
	 */
	public Dockable dockable() {
		return dockable(uid("dockable"));
	}

	/**
	 * @param identifier
	 * 		Identifier to assign to the created dockable.
	 *
	 * @return New dockable.
	 */
	public Dockable dockable(String identifier) {
		return new Dockable(bento, identifier);
	}

	/**
	 * @return New root container.
	 *
	 * @see Bento#registerRoot(DockContainerRootBranch)
	 * @see Bento#unregisterRoot(DockContainerRootBranch)
	 */
	public DockContainerRootBranch root() {
		return root(uid("croot"));
	}


	/**
	 * @param identifier
	 * 		Identifier to assign to the created container.
	 *
	 * @return New root container.
	 *
	 * @see Bento#registerRoot(DockContainerRootBranch)
	 * @see Bento#unregisterRoot(DockContainerRootBranch)
	 */
	public DockContainerRootBranch root(String identifier) {
		DockContainerRootBranch root = newRoot(identifier);
		if (branchInitializer != null)
			branchInitializer.accept(root);
		return root;
	}

	/**
	 * @return New branch container.
	 */
	public DockContainerBranch branch() {
		return branch(uid("cbranch"));
	}

	/**
	 * @param identifier
	 * 		Identifier to assign to the created container.
	 *
	 * @return New branch container.
	 */
	public DockContainerBranch branch(String identifier) {
		DockContainerBranch branch = newBranch(identifier);
		if (branchInitializer != null)
			branchInitializer.accept(branch);
		return branch;
	}

	/**
	 * @return New leaf container.
	 */
	public DockContainerLeaf leaf() {
		return leaf(uid("cleaf"));
	}

	/**
	 * @param identifier
	 * 		Identifier to assign to the created container.
	 *
	 * @return New leaf container.
	 */
	public DockContainerLeaf leaf(String identifier) {
		DockContainerLeaf leaf = newLeaf(identifier);
		if (leafInitializer != null)
			leafInitializer.accept(leaf);
		return leaf;
	}

	/**
	 * Creates a root container, for {@link #root(String)} to initialize.
	 *
	 * @param identifier
	 * 		Identifier to assign to the created container.
	 *
	 * @return New root container.
	 */
	protected DockContainerRootBranch newRoot(String identifier) {
		return new DockContainerRootBranch(bento, identifier);
	}

	/**
	 * Creates a branch container, for {@link #branch(String)} to initialize.
	 *
	 * @param identifier
	 * 		Identifier to assign to the created container.
	 *
	 * @return New branch container.
	 */
	protected DockContainerBranch newBranch(String identifier) {
		return new DockContainerBranch(bento, identifier);
	}

	/**
	 * Creates a leaf container, for {@link #leaf(String)} to initialize.
	 *
	 * @param identifier
	 * 		Identifier to assign to the created container.
	 *
	 * @return New leaf container.
	 */
	protected DockContainerLeaf newLeaf(String identifier) {
		return new DockContainerLeaf(bento, identifier);
	}

	/**
	 * Sets an action to run on every branch container, including roots, as soon as it is created by this builder.
	 * <p>
	 * Not every container is created by the application. Branches are also made by this builder when the user splits
	 * a leaf by dragging a dockable to its edge, or when a saved layout is restored. Anything that is not the default
	 * should be set here to apply to those as well. The creator of a container can still change anything after.
	 * <p>
	 * Containers made directly with a constructor, and not by this builder, are not initialized.
	 * Subclasses should override {@link #newBranch(String)} and not {@link #branch(String)} to keep this working.
	 *
	 * @param initializer
	 * 		Action to run on new branches, or {@code null} to do nothing.
	 */
	public void setBranchInitializer(@Nullable Consumer<DockContainerBranch> initializer) {
		this.branchInitializer = initializer;
	}

	/**
	 * Sets an action to run on every leaf container as soon as it is created by this builder.
	 *
	 * @param initializer
	 * 		Action to run on new leaves, or {@code null} to do nothing.
	 *
	 * @see #setBranchInitializer(Consumer)
	 */
	public void setLeafInitializer(@Nullable Consumer<DockContainerLeaf> initializer) {
		this.leafInitializer = initializer;
	}

	/**
	 * @param prefix
	 * 		Prefix to use for the identifier.
	 *
	 * @return Unique identifier.
	 */
	public static String uid(String prefix) {
		StringBuilder suffix = new StringBuilder(8);
		for (int i = 0; i < 8; i++)
			suffix.append((char) RANDOM.nextInt('A', 'Z'));
		return prefix + ":" + suffix;
	}
}
