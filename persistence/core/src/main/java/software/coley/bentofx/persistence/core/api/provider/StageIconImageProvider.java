package software.coley.bentofx.persistence.core.api.provider;

import javafx.scene.image.Image;

import java.util.Collection;

/**
 * Supplies the icon {@link Image}s for restored {@code DragDropStage}s.
 *
 * <p>Every restored {@code DragDropStage} receives the same icons, so stages
 * restored from one layout cannot have different icons from each other.</p>
 *
 * @author Phil Bryant
 */
public interface StageIconImageProvider {

	/**
	 * {@return the icon {@link Image}s for a restored {@code DragDropStage}, in
	 * the sizes the application provides.}
	 */
	Collection<Image> getStageIcons();
}
