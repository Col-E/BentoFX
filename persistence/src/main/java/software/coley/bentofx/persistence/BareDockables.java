package software.coley.bentofx.persistence;

import javafx.scene.control.Label;
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.persistence.model.DockableData;

/**
 * Makes placeholder dockables for when a saved layout has a dockable
 * that is not in the live layout, and does not provide a way to make it.
 *
 * @author Matt Coley
 */
public final class BareDockables {
	/** Style class of the content. */
	public static final String STYLE_CLASS = "bare-dockable";

	private BareDockables() {}

	/**
	 * @param builder
	 * 		Builder to make a dockable with.
	 * @param data
	 * 		Data of the dockable that could not be restored.
	 *
	 * @return Placeholder dockable for the missing one.
	 */
	public static Dockable create(DockBuilding builder, DockableData data) {
		Dockable dockable = builder.dockable(data.id());
		dockable.setTitle(data.title() != null ? data.title() : data.id());

		Label content = new Label("The content of this dockable could not be restored.\nDockable: " + data.id());
		content.getStyleClass().add(STYLE_CLASS);
		content.setWrapText(true);
		dockable.setNode(content);

		dockable.getProperties().put(PersistenceKeys.BARE_DOCKABLE, Boolean.TRUE);
		return dockable;
	}
}
