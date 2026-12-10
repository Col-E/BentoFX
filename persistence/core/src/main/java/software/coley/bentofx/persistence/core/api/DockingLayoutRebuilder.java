package software.coley.bentofx.persistence.core.api;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.persistence.core.api.provider.BentoProvider;
import software.coley.bentofx.persistence.core.api.provider.DockContainerLeafMenuFactoryProvider;
import software.coley.bentofx.persistence.core.api.provider.DockableContentProvider;
import software.coley.bentofx.persistence.core.api.provider.StageIconImageProvider;
import software.coley.bentofx.persistence.core.api.state.BentoState;
import software.coley.bentofx.persistence.core.impl.DefaultDockingLayoutRebuilder;

import java.util.List;
import java.util.Objects;

/**
 * Rebuilds a {@link DockingLayout} from {@link BentoState}s.
 *
 * @author Phil Bryant
 */
public interface DockingLayoutRebuilder {

	/**
	 * {@return a new {@link DockingLayoutRebuilder}.}
	 *
	 * @param bentoProvider supplies the {@code Bento}s the rebuilt layout
	 * belongs to.
	 * @param dockableContentProvider supplies the content for each dockable
	 * identifier.
	 * @param stageIconImageProvider supplies icons for rebuilt
	 * {@code DragDropStage}s, or {@code null} to rebuild them without icons.
	 * @param leafMenuFactoryProvider supplies the per-leaf menu factory, or
	 * {@code null} to restore leaves without a factory.
	 * @throws NullPointerException when {@code bentoProvider} or
	 * {@code dockableContentProvider} is {@code null}.
	 */
	static DockingLayoutRebuilder create(
			final BentoProvider bentoProvider,
			final DockableContentProvider dockableContentProvider,
			final @Nullable StageIconImageProvider stageIconImageProvider,
			final @Nullable DockContainerLeafMenuFactoryProvider leafMenuFactoryProvider
	) {
		return new DefaultDockingLayoutRebuilder(
				Objects.requireNonNull(bentoProvider, "bentoProvider"),
				Objects.requireNonNull(
						dockableContentProvider,
						"dockableContentProvider"
				),
				stageIconImageProvider,
				leafMenuFactoryProvider
		);
	}

	/**
	 * {@return a {@link DockingLayout} rebuilt from the supplied state.}
	 *
	 * <p>The returned layout's root branches are not attached to a
	 * {@code Scene}, and its drag/drop stages are not shown. A dockable whose
	 * content the {@link DockableContentProvider} cannot supply is left out. A
	 * drag/drop stage whose state does not record whether it was showing is
	 * treated as showing.</p>
	 *
	 * <p>This method should only be called on the JavaFX Application
	 * Thread.</p>
	 *
	 * @param bentoStates the state to rebuild.
	 * @throws NullPointerException when {@code bentoStates} is {@code null}.
	 */
	DockingLayout rebuild(List<BentoState> bentoStates);
}
