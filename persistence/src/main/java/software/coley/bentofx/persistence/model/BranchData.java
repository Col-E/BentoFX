package software.coley.bentofx.persistence.model;

import javafx.geometry.Orientation;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Saved state of a branch, a container that splits its space between child containers.
 *
 * @param id
 * 		Identifier of the branch.
 * @param orientation
 * 		Direction of the split, or {@code null} to leave the live value alone.
 * @param dividerPositions
 * 		Position of each divider, as a fraction {@code 0} to {@code 1} of the branch's size at the time of saving.
 * 		One less than the number of children. {@code null} to leave the live positions alone.
 * @param children
 * 		Child containers, in order.
 * @param pruneWhenEmpty
 * 		See {@link ChildData#pruneWhenEmpty()}.
 * @param resizableWithParent
 * 		See {@link ChildData#resizableWithParent()}.
 * @param sizePx
 * 		See {@link ChildData#sizePx()}.
 * @param attributes
 * 		Extra data added by the application.
 *
 * @author Matt Coley
 */
public record BranchData(String id,
                         @Nullable Orientation orientation,
                         @Nullable List<Double> dividerPositions,
                         List<ChildData> children,
                         @Nullable Boolean pruneWhenEmpty,
                         @Nullable Boolean resizableWithParent,
                         @Nullable Double sizePx,
                         Attributes attributes) implements ChildData {
	/**
	 * @throws IllegalArgumentException
	 * 		When the identifier is blank, the number of divider positions does not match the number of children,
	 * 		a position is not within {@code 0} to {@code 1}, or the size is negative.
	 */
	public BranchData {
		ModelChecks.identifier(id);
		children = ModelChecks.copy(children, "children");
		dividerPositions = ModelChecks.fractions(dividerPositions, "dividerPositions");
		if (dividerPositions != null && dividerPositions.size() != Math.max(0, children.size() - 1))
			throw new IllegalArgumentException("Branch '" + id + "' has " + children.size() + " children, which needs "
					+ Math.max(0, children.size() - 1) + " divider positions, not " + dividerPositions.size());
		ModelChecks.nonNegative(sizePx, "sizePx");
		ModelChecks.required(attributes, "attributes");
	}

	/**
	 * @param orientation
	 * 		New orientation, or {@code null} to leave the live value alone.
	 *
	 * @return Copy with {@link #orientation()} changed.
	 */
	public BranchData withOrientation(@Nullable Orientation orientation) {
		return new BranchData(id, orientation, dividerPositions, children, pruneWhenEmpty, resizableWithParent, sizePx, attributes);
	}

	/**
	 * @param dividerPositions
	 * 		New positions, one fewer than the children, or {@code null} to leave the live positions alone.
	 *
	 * @return Copy with {@link #dividerPositions()} changed.
	 */
	public BranchData withDividerPositions(@Nullable List<Double> dividerPositions) {
		return new BranchData(id, orientation, dividerPositions, children, pruneWhenEmpty, resizableWithParent, sizePx, attributes);
	}

	/**
	 * @param pruneWhenEmpty
	 * 		New value, or {@code null} to leave the live value alone.
	 *
	 * @return Copy with {@link #pruneWhenEmpty()} changed.
	 */
	public BranchData withPruneWhenEmpty(@Nullable Boolean pruneWhenEmpty) {
		return new BranchData(id, orientation, dividerPositions, children, pruneWhenEmpty, resizableWithParent, sizePx, attributes);
	}

	/**
	 * @param resizableWithParent
	 * 		New value, or {@code null} to leave the live value alone.
	 *
	 * @return Copy with {@link #resizableWithParent()} changed.
	 */
	public BranchData withResizableWithParent(@Nullable Boolean resizableWithParent) {
		return new BranchData(id, orientation, dividerPositions, children, pruneWhenEmpty, resizableWithParent, sizePx, attributes);
	}

	/**
	 * @param sizePx
	 * 		New size, or {@code null} to leave the live size alone.
	 *
	 * @return Copy with {@link #sizePx()} changed.
	 */
	public BranchData withSizePx(@Nullable Double sizePx) {
		return new BranchData(id, orientation, dividerPositions, children, pruneWhenEmpty, resizableWithParent, sizePx, attributes);
	}
}
