package software.coley.bentofx.persistence.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link FormatVersion}.
 */
class FormatVersionTest {
	@Test
	void sameMajorIsReadableWhateverTheMinor() {
		FormatVersion reader = new FormatVersion(2, 3);
		assertThat(reader.isReadable(new FormatVersion(2, 0))).isTrue();
		assertThat(reader.isReadable(new FormatVersion(2, 3))).isTrue();
		assertThat(reader.isReadable(new FormatVersion(2, 9))).isTrue();
	}

	@Test
	void differentMajorIsNotReadable() {
		FormatVersion reader = new FormatVersion(2, 3);
		assertThat(reader.isReadable(new FormatVersion(1, 3))).isFalse();
		assertThat(reader.isReadable(new FormatVersion(3, 0))).isFalse();
	}

	@Test
	void negativeNumbersAreRejected() {
		assertThatThrownBy(() -> new FormatVersion(-1, 0)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new FormatVersion(0, -1)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void toStringIsMajorDotMinor() {
		assertThat(new FormatVersion(1, 4)).hasToString("1.4");
	}
}
