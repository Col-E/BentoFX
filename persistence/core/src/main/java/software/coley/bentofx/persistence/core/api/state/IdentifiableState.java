package software.coley.bentofx.persistence.core.api.state;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Identifiable;

import java.util.Objects;

/**
 * Represents the layout state of an {@link Identifiable}.
 *
 * <p>Instances should be immutable, so that a state can be read from any
 * thread.</p>
 *
 * @author Phil Bryant
 */
public abstract class IdentifiableState implements Identifiable {

	private final String identifier;

	/**
	 * Constructor.
	 * @param identifier the identifier distinguishing this state from other
	 * states of the same type.
	 */
	protected IdentifiableState(
			final String identifier
	) {
		this.identifier = Objects.requireNonNull(identifier);
	}

	/**
	 * {@return the identifier distinguishing this state from other states of
	 * the same type.}
	 */
	@Override
	public String getIdentifier() {
		return identifier;
	}

	/**
	 * Compares this state with another by exact runtime type and by every
	 * persisted field, this class contributing the identifier.
	 *
	 * <p>Two states are equal when they would restore the same layout. The
	 * runtime types must match exactly, so a state is never equal to an
	 * instance of a subclass or a superclass, even one with the same field
	 * values.</p>
	 *
	 * <p>A subclass that adds fields should call {@code super.equals(o)} first,
	 * and then compare its own fields.</p>
	 *
	 * @param o the object to compare against, may be {@code null}.
	 *
	 * @return {@code true} when {@code o} has exactly this runtime type and
	 * equal values for every persisted field.
	 */
	// EqualsGetClass: deliberate. A root branch state adds no field to a branch
	// state but restores differently, and subclasses may add fields, which
	// instanceof cannot compare symmetrically. DockContainerRootBranchStateTest
	// pins it.
	@SuppressWarnings("EqualsGetClass")
	@Override
	public boolean equals(final @Nullable Object o) {
		if (this == o) {
			return true;
		}

		if (o == null || getClass() != o.getClass()) {
			return false;
		}

		return identifier.equals(((IdentifiableState) o).identifier);
	}

	/**
	 * {@return a hash code consistent with {@link #equals(Object)}, this class
	 * contributing the identifier.}
	 *
	 * <p>A subclass that adds fields should include {@code super.hashCode()} in
	 * its own hash code.</p>
	 */
	@Override
	public int hashCode() {
		return identifier.hashCode();
	}
}
