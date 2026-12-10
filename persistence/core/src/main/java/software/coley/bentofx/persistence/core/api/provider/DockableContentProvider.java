package software.coley.bentofx.persistence.core.api.provider;

import software.coley.bentofx.dockable.Dockable;

import java.util.Optional;

/**
 * Implemented by the application to supply the content of each
 * {@link Dockable} in a restored layout.
 *
 * <p>A persisted layout records only the identifier of each {@link Dockable}
 * and where it was placed. It records none of the {@link Dockable}'s properties
 * or content. Implementations are responsible for all of them, and return them
 * as a {@link DockableContent} that carries the title, tooltip, node, and other
 * user interface components.</p>
 *
 * <p>Because nothing else is recorded, a property the application changes while
 * it runs is not restored by itself. Implementations derive it again when the
 * {@link Dockable} is next rebuilt. To change properties while the application
 * runs, see
 * {@link DockableContent.DockableContentBuilder#setDockableConsumer}.</p>
 *
 * @author Phil Bryant
 */
public interface DockableContentProvider {

	/**
	 * Rebuilds the content of the {@link Dockable} with the given identifier.
	 *
	 * <p>Implementations must return an empty {@link Optional} when the
	 * {@link Dockable} cannot be rebuilt, and must never return {@code null}.</p>
	 *
	 * <p>This method should only be called on the JavaFX Application Thread.
	 * Implementations may therefore create the JavaFX nodes the returned content
	 * carries.</p>
	 *
	 * @param id the identifier of the {@link Dockable}, as recorded in the layout.
	 * @return the {@link DockableContent} for the {@link Dockable}, or an empty
	 * {@link Optional} when it cannot be rebuilt.
	 */
	Optional<DockableContent> getDockableContent(String id);
}
