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

	/**
	 * @param title
	 * 		New title, or {@code null} to leave the live title alone.
	 *
	 * @return Copy with the title changed.
	 */
	public DockableData withTitle(@Nullable String title) {
		return new DockableData(id, title, dragGroupMask, closable, canBeDragged, canBeDroppedToNewWindow, attributes);
	}

	/**
	 * @param dragGroupMask
	 * 		New drag group mask, or {@code null} to leave the live value alone.
	 *
	 * @return Copy with the drag group mask changed.
	 */
	public DockableData withDragGroupMask(@Nullable Integer dragGroupMask) {
		return new DockableData(id, title, dragGroupMask, closable, canBeDragged, canBeDroppedToNewWindow, attributes);
	}

	/**
	 * @param closable
	 * 		New value, or {@code null} to leave the live value alone.
	 *
	 * @return Copy with {@link #closable()} changed.
	 */
	public DockableData withClosable(@Nullable Boolean closable) {
		return new DockableData(id, title, dragGroupMask, closable, canBeDragged, canBeDroppedToNewWindow, attributes);
	}

	/**
	 * @param canBeDragged
	 * 		New value, or {@code null} to leave the live value alone.
	 *
	 * @return Copy with {@link #canBeDragged()} changed.
	 */
	public DockableData withCanBeDragged(@Nullable Boolean canBeDragged) {
		return new DockableData(id, title, dragGroupMask, closable, canBeDragged, canBeDroppedToNewWindow, attributes);
	}

	/**
	 * @param canBeDroppedToNewWindow
	 * 		New value, or {@code null} to leave the live value alone.
	 *
	 * @return Copy with {@link #canBeDroppedToNewWindow()} changed.
	 */
	public DockableData withCanBeDroppedToNewWindow(@Nullable Boolean canBeDroppedToNewWindow) {
		return new DockableData(id, title, dragGroupMask, closable, canBeDragged, canBeDroppedToNewWindow, attributes);
	}
}
