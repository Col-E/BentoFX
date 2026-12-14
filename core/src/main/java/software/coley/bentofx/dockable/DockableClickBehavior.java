package software.coley.bentofx.dockable;

import javafx.scene.control.ContextMenu;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import software.coley.bentofx.control.Header;
import software.coley.bentofx.layout.container.DockContainerLeaf;

/**
 * Click operations.
 *
 * @author Matt Coley
 */
public interface DockableClickBehavior {
	/** Key in {@link Header#getProperties()} for the header's currently shown context menu. */
	String CONTEXT_MENU_KEY = "bento-header-context-menu";

	/**
	 * Handles what happens when a {@link Dockable} represented by a {@link Header} is clicked.
	 *
	 * @param container
	 * 		The containing leaf that holds the dockable.
	 * @param dockable
	 * 		The clicked dockable.
	 * @param header
	 * 		The clicked header representing the dockable.
	 * @param e
	 * 		The click event.
	 */
	default void onMouseClick(DockContainerLeaf container,
	                          Dockable dockable,
	                          Header header,
	                          MouseEvent e) {
		// Primary click --> select dockable if not selected, otherwise toggle collapsed state.
		if (e.getButton() == MouseButton.PRIMARY) {
			if (container.getSelectedDockable() == dockable || container.isCollapsed()) {
				container.toggleCollapse(dockable);
			} else if (container.getSelectedDockable() != dockable) {
				container.selectDockable(dockable);
				header.requestFocus();
			}
		}

		// Secondary click --> populate context menu
		if (e.getButton() == MouseButton.SECONDARY) {
			// Show if a menu was provided
			DockableMenuFactory factory = dockable.getContextMenuFactory();
			if (factory != null) {
				// Close any menu we previously showed for this header, otherwise repeated
				// secondary clicks on the same header stack up additional menus.
				if (header.getProperties().remove(CONTEXT_MENU_KEY) instanceof ContextMenu previous)
					previous.hide();

				// Rebuild and show the menu for this header.
				ContextMenu menu = factory.build(dockable);
				if (menu != null) {
					header.getProperties().put(CONTEXT_MENU_KEY, menu);
					menu.setAutoHide(true);
					menu.show(header, e.getScreenX(), e.getScreenY());
				}
			}
		}
	}
}
