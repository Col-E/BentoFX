package software.coley.bentofx.persistence.core.api.provider;

import software.coley.bentofx.Bento;
import software.coley.bentofx.persistence.core.impl.provider.DefaultBentoProvider;

import java.util.Collection;
import java.util.Optional;

/**
 * Resolves the application-managed {@link Bento} instances, whose layouts are
 * saved and restored.
 *
 * <p>The application must provide and manage the {@link Bento} instances because
 * the framework cannot find them on its own and only the application knows how
 * long they live.</p>
 *
 * <p>When an application's set of {@link Bento}s is known,
 * {@link #createBentoProvider(Bento...)} can be used to create a default
 * implementation. Otherwise, when the {@link Bento}s are created, replaced or
 * discarded during application execution, implement this interface directly.</p>
 *
 * @author Phil Bryant
 */
public interface BentoProvider {

	/**
	 * {@return the default {@link BentoProvider} implementation.}
	 *
	 * <p>This method should only be used for the case in which a fixed set of
	 * {@link Bento}s is known at application start-up. The collection of managed
	 * {@link Bento}s is not mutable through this interface, so an application
	 * that adds or removes {@link Bento}s after start-up should implement the
	 * {@link BentoProvider} interface itself.</p>
	 *
	 * <p><b>The callers of this method must maintain references to each
	 * {@link Bento}</b>, because they are held weakly. When a {@link Bento} the
	 * application no longer references becomes collectable, it is removed from
	 * the saved layout without warning.</p>
	 *
	 * @param bentos the {@link Bento}s whose layouts are to be saved and restored.
	 */
	static BentoProvider createBentoProvider(final Bento... bentos) {
		return new DefaultBentoProvider(bentos);
	}

	/**
	 * {@return an {@code Optional<Bento>} with the given identifier.}
	 * Implementations should return an empty {@code Optional<Bento>} when a
	 * {@link Bento} with the specified identifier cannot be found.
	 *
	 * @param identifier the identifier of the {@link Bento} to be returned.
	 */
	Optional<Bento> getBento(String identifier);

	/**
	 * {@return a {@link Collection} of all {@link Bento} whose layouts are to be
	 * saved and restored.}
	 */
	Collection<Bento> getAllBentos();
}
