package software.coley.bentofx.persistence.core.api;

import software.coley.bentofx.persistence.core.api.provider.BentoProvider;
import software.coley.bentofx.persistence.core.api.state.BentoState;
import software.coley.bentofx.persistence.core.impl.DefaultBentoStateCapturer;

import java.util.List;
import java.util.Objects;

/**
 * Captures the state of every available {@code Bento} as {@link BentoState}s.
 *
 * @author Phil Bryant
 */
public interface BentoStateCapturer {

	/**
	 * {@return a new {@link BentoStateCapturer} for the {@code Bento}s the
	 * provider supplies.}
	 *
	 * @param bentoProvider supplies the {@code Bento}s to capture.
	 * @throws NullPointerException when {@code bentoProvider} is {@code null}.
	 */
	static BentoStateCapturer create(final BentoProvider bentoProvider) {
		return new DefaultBentoStateCapturer(
				Objects.requireNonNull(bentoProvider, "bentoProvider")
		);
	}

	/**
	 * {@return the captured state of every available {@code Bento}, in the order
	 * the {@link BentoProvider} reports them.}
	 *
	 * <p>Each {@link BentoState} holds the identifier of its {@code Bento}, its
	 * root branches, and the {@code DragDropStage}s whose scene root is one of
	 * its root branches. Only root branches attached to a {@code Scene} are
	 * captured.</p>
	 *
	 * <p>This method should only be called on the JavaFX Application
	 * Thread.</p>
	 */
	List<BentoState> capture();
}
