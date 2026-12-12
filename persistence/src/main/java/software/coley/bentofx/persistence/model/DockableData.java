package software.coley.bentofx.persistence.model;

import org.jspecify.annotations.Nullable;

/**
 * Saved state of a dockable.
 *
 * @param id
 * 		Identifier of the dockable.
 * @param title
 * 		Title, or {@code null} to leave the live title alone.
 * @param dragGroupMask
 * 		Drag group mask, or {@code null} to leave the live value alone.
 * @param closable
 * 		Whether the dockable can be closed, or {@code null} to leave the live value alone.
 * @param canBeDragged
 * 		Whether the dockable can be dragged, or {@code null} to leave the live value alone.
 * @param canBeDroppedToNewWindow
 * 		Whether the dockable can be dropped into a new window, or {@code null} to leave the live value alone.
 * @param attributes
 * 		Extra data added by the application.
 *
 * @author Matt Coley
 */
public record DockableData(String id,
                           @Nullable String title,
                           @Nullable Integer dragGroupMask,
                           @Nullable Boolean closable,
                           @Nullable Boolean canBeDragged,
                           @Nullable Boolean canBeDroppedToNewWindow,
                           Attributes attributes) {
	/**
	 * @throws IllegalArgumentException
	 * 		When the identifier is blank.
	 */
	public DockableData {
		ModelChecks.identifier(id);
		ModelChecks.required(attributes, "attributes");
	}
}
