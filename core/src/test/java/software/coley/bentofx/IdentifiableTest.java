package software.coley.bentofx;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link Identifiable}.
 *
 * @author Phil Bryant
 */
class IdentifiableTest {
	private static final String IDENTIFIER = "identifiable-1";
	private static final String OTHER_IDENTIFIER = "identifiable-2";

	@Test
	void matchesIdentityIsTrueWhenTheOtherObjectHasTheSameIdentifier() {
		Identifiable subject = newIdentifiableImpl(IDENTIFIER);
		Identifiable other = newIdentifiableImpl(IDENTIFIER);

		assertThat(subject.matchesIdentity(other))
				.describedAs("matchesIdentity() for two objects with the same identifier")
				.isTrue();
	}

	@Test
	void matchesIdentityIsFalseWhenTheOtherObjectHasADifferentIdentifier() {
		Identifiable subject = newIdentifiableImpl(IDENTIFIER);
		Identifiable other = newIdentifiableImpl(OTHER_IDENTIFIER);

		assertThat(subject.matchesIdentity(other))
				.describedAs("matchesIdentity() for objects with different identifiers")
				.isFalse();
	}

	@Test
	void matchesIdentityIsFalseWhenTheOtherObjectIsNull() {
		Identifiable subject = newIdentifiableImpl(IDENTIFIER);

		// Comparing to null should return false, as null is not something with an identity to compare to.
		assertThat(subject.matchesIdentity(null))
				.describedAs("matchesIdentity(null)")
				.isFalse();
	}

	/**
	 * @param identifier
	 * 		the identifier to return.
	 *
	 * @return an {@link Identifiable} whose {@link Identifiable#getIdentifier()} is the given identifier.
	 */
	private static Identifiable newIdentifiableImpl(final String identifier) {
		return () -> identifier;
	}
}
