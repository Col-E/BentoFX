package software.coley.bentofx.persistence.core.api.storage;

import java.util.Locale;
import java.util.Objects;

import static java.lang.Character.isAlphabetic;
import static java.lang.Character.isDigit;

/**
 * Derives layout identifiers from layout display names.
 *
 * @author Phil Bryant
 */
public final class LayoutNames {

	/**
	 * The most characters a derived layout identifier may run to.
	 *
	 * <p>Well short of what storage allows, so that a long name is shortened
	 * here rather than refused there.</p>
	 */
	private static final int MAX_LAYOUT_IDENTIFIER_LENGTH = 64;

	private LayoutNames() {
		throw new UnsupportedOperationException(
				"Utility classes should not be instantiated."
		);
	}

	/**
	 * {@return the layout identifier derived from the display name, or an empty
	 * string when the name holds no letters or digits.}
	 *
	 * <p>The result can still be empty, reserved, or a device name, so it
	 * should be checked with {@link LayoutIdentifiers#findUserLayoutProblem(String)}
	 * before it is used.</p>
	 *
	 * @param displayName the display name to derive the identifier from.
	 * @throws NullPointerException if {@code displayName} is {@code null}.
	 */
	public static String getIdentifier(final String displayName) {
		Objects.requireNonNull(displayName, "displayName");

		// Truncate the display name before normalizing rather than after.
		// Normalizing only ever shortens, so truncating first bounds the
		// identifier without leaving the dash that a cut through a run of
		// punctuation would.
		final String truncateName =
				displayName.length() <= MAX_LAYOUT_IDENTIFIER_LENGTH ?
						displayName :
						displayName.substring(0, MAX_LAYOUT_IDENTIFIER_LENGTH);

		// A single pass instead of chained regexes: quantified regexes applied
		// one after another over the same input can backtrack super-linearly
		// on pathological input, and a plain scan is both faster and immune to
		// that by construction.
		final String lowercase = truncateName.toLowerCase(Locale.ROOT);

		final StringBuilder identifier =
				new StringBuilder(lowercase.length());

		boolean pendingSeparator = false;

		for (final int codePoint : lowercase.codePoints().toArray()) {
			if (isAlphabetic(codePoint) || isDigit(codePoint)) {
				if (pendingSeparator && !identifier.isEmpty()) {
					identifier.append('-');
				}
				identifier.appendCodePoint(codePoint);
				pendingSeparator = false;
			} else {
				pendingSeparator = true;
			}
		}

		return identifier.toString();
	}
}
