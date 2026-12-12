package software.coley.bentofx.persistence.model;

import javafx.geometry.Side;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Saved state of a leaf, a container that shows dockables as tabs.
 *
 * @param id
 * 		Identifier of the leaf.
 * @param side
 * 		Side the tab headers are on, or {@code null} to leave the live value alone.
 * @param collapsed
 * 		Whether the leaf is collapsed, or {@code null} to leave the live state alone.
 * @param uncollapsedSize
 * 		Size in pixels the leaf has when it is not collapsed, along the axis of its side. {@code null} to leave the
 * 		live value alone, or when it was not known because nothing had been laid out yet.
 * @param selected
 * 		Identifier of the selected dockable, which must be one of the {@code dockables}.
 * 		{@code null} when there is no selection, as in a collapsed leaf. A restore selects it, and then collapses.
 * @param canSplit
 * 		Whether dockables can be dropped on the leaf to split it, or {@code null} to leave the live value alone.
 * @param dockables
 * 		Dockables in the leaf, in order.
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
public record LeafData(String id,
                       @Nullable Side side,
                       @Nullable Boolean collapsed,
                       @Nullable Double uncollapsedSize,
                       @Nullable String selected,
                       @Nullable Boolean canSplit,
                       List<DockableData> dockables,
                       @Nullable Boolean pruneWhenEmpty,
                       @Nullable Boolean resizableWithParent,
                       @Nullable Double sizePx,
                       Attributes attributes) implements ChildData {
	/**
	 * @throws IllegalArgumentException
	 * 		When the identifier is blank, a size is negative, the uncollapsed size is not positive,
	 * 		or the selected dockable is not in the leaf.
	 */
	public LeafData {
		ModelChecks.identifier(id);
		dockables = ModelChecks.copy(dockables, "dockables");
		ModelChecks.nonNegative(sizePx, "sizePx");
		if (uncollapsedSize != null && !(uncollapsedSize > 0 && Double.isFinite(uncollapsedSize)))
			throw new IllegalArgumentException("uncollapsedSize must be positive and finite: " + uncollapsedSize);
		if (selected != null && dockables.stream().noneMatch(d -> d.id().equals(selected)))
			throw new IllegalArgumentException("Leaf '" + id + "' selects '" + selected + "', which is not one of its dockables");
		ModelChecks.required(attributes, "attributes");
	}
}
