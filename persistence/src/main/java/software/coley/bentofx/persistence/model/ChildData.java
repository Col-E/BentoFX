package software.coley.bentofx.persistence.model;

import org.jspecify.annotations.Nullable;

/**
 * Saved state of a container that is inside a branch.
 *
 * @author Matt Coley
 * @see BranchData
 * @see LeafData
 */
public sealed interface ChildData permits BranchData, LeafData {
	/**
	 * @return Identifier of the container.
	 */
	String id();

	/**
	 * @return Whether the container is removed when it has nothing left in it,
	 * or {@code null} to leave the live value alone.
	 */
	@Nullable Boolean pruneWhenEmpty();

	/**
	 * @return Whether the container is resized along with its parent,
	 * or {@code null} to leave the live value alone.
	 */
	@Nullable Boolean resizableWithParent();

	/**
	 * @return Size in pixels along its parent's axis. Only saved for containers that are not
	 * {@link #resizableWithParent() resizable with their parent}, since for these the size is not a fraction of the parent.
	 * {@code null} when not saved, or when it was not known because nothing had been laid out yet.
	 */
	@Nullable Double sizePx();

	/**
	 * @return Extra data added by the application.
	 */
	Attributes attributes();
}
