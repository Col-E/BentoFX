package software.coley.bentofx.persistence.core.api.provider;

import software.coley.bentofx.Identifiable;

/**
 * One of possibly several implementations of the same type, from which one
 * can be selected.
 *
 * @author Phil Bryant
 */
public interface Candidate extends Identifiable {

	/**
	 * {@return {@code true} when this candidate should be selected if more than
	 * one candidate of the same type is available and none was selected by its
	 * identifier, otherwise {@code false}.}
	 *
	 * <p>At most one candidate of a type should return {@code true}. The default
	 * implementation returns {@code false}.</p>
	 */
	default boolean isDefault() {
		return false;
	}
}
