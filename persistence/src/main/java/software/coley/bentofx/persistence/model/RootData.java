package software.coley.bentofx.persistence.model;

import org.jspecify.annotations.Nullable;

/**
 * Saved state of a root container, and the window it is in.
 * <p>
 * A root is a branch that has no parent, so it has the state of a branch, and its
 * {@link BranchData#resizableWithParent() resizableWithParent} and {@link BranchData#sizePx() sizePx} are {@code null}.
 *
 * @param branch
 * 		State of the root as a branch.
 * @param window
 * 		State of the window, or {@code null} when there is none, or to leave the live window alone.
 *
 * @author Matt Coley
 */
public record RootData(BranchData branch, @Nullable WindowData window) {
	/**
	 * @throws IllegalArgumentException
	 * 		When the branch has a size or resize flag, which only make sense for a child of another branch.
	 */
	public RootData {
		ModelChecks.required(branch, "branch");
		if (branch.resizableWithParent() != null || branch.sizePx() != null)
			throw new IllegalArgumentException("Root '" + branch.id() + "' has no parent, so it has no resizableWithParent or sizePx");
	}

	/**
	 * @return Identifier of the root.
	 */
	public String id() {
		return branch.id();
	}

	/**
	 * @param window
	 * 		New state of the window, or {@code null} to leave the live window alone.
	 *
	 * @return Copy with {@link #window()} changed.
	 */
	public RootData withWindow(@Nullable WindowData window) {
		return new RootData(branch, window);
	}
}
