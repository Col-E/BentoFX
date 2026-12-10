package software.coley.bentofx.persistence.core.api.storage;

import org.jspecify.annotations.Nullable;
import software.coley.bentofx.persistence.core.api.storage.LayoutIdentifierProblem.Parameter;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static java.util.Objects.requireNonNull;
import static software.coley.bentofx.persistence.core.api.storage.LayoutIdentifierProblem.Parameter.*;
import static software.coley.bentofx.persistence.core.api.storage.LayoutIdentifierProblem.Rule.*;

/**
 * The rules for the two identifiers that name a stored docking layout, and the
 * layout identifiers this framework reserves.
 *
 * <p>A stored layout is named by a layout identifier together with a codec
 * identifier. A usable pair can be stored by every {@link LayoutStorage}
 * implementation, so the rules are those of a single file name, applied on
 * every platform.</p>
 *
 * @author Phil Bryant
 */
public final class LayoutIdentifiers {

	/**
	 * The most characters the two identifiers may take together, counting the
	 * separator between them.
	 */
	public static final int MAX_JOINED_LENGTH = 255;

	/**
	 * The identifier of the session layout, the layout that follows the
	 * session.
	 *
	 * <p>Reserved, not invalid. Every operation accepts it, but a layout a user
	 * names cannot use it. See {@link #isReserved(String)}.</p>
	 */
	public static final String SESSION_LAYOUT_IDENTIFIER = "session";

	/**
	 * The identifier of the entry that records which groups exist.
	 */
	public static final String GROUP_CATALOG_LAYOUT_IDENTIFIER = "groups";

	/**
	 * The identifier of the entry that records which named layout is active.
	 */
	public static final String ACTIVE_LAYOUT_IDENTIFIER = "activeLayout";

	/**
	 * The identifier of the entry that records the default layout's
	 * arrangement as it was last applied.
	 */
	public static final String DEFAULT_LAYOUT_IDENTIFIER = "defaultLayout";

	/**
	 * Identifiers this framework has taken for itself.
	 *
	 * <p>Compared without case, because a file name is case-insensitive on
	 * Windows and macOS.</p>
	 */
	private static final Set<String> RESERVED_LAYOUT_IDENTIFIERS = Set.of(
			SESSION_LAYOUT_IDENTIFIER.toUpperCase(Locale.ROOT),
			GROUP_CATALOG_LAYOUT_IDENTIFIER.toUpperCase(Locale.ROOT),
			ACTIVE_LAYOUT_IDENTIFIER.toUpperCase(Locale.ROOT),
			DEFAULT_LAYOUT_IDENTIFIER.toUpperCase(Locale.ROOT)
	);

	/**
	 * Names that resolve to a device rather than to a file, whichever directory
	 * they are used in. Matched against the identifier and against what
	 * precedes its first {@code .}, because {@code NUL.txt} and
	 * {@code NUL.tar.gz} are both the device.
	 *
	 * <p>The superscript forms are reserved as well. Windows reads the ISO/IEC
	 * 8859-1 superscript digits as digits, so {@code COM} followed by a
	 * superscript one is a device too. They are written as escapes to keep this
	 * source ASCII, because a literal mangled by a source encoding would
	 * silently stop matching.</p>
	 */
	private static final Set<String> RESERVED_DEVICE_NAMES = Set.of(
			"CON",
			"PRN",
			"AUX",
			"NUL",
			"COM1",
			"COM2",
			"COM3",
			"COM4",
			"COM5",
			"COM6",
			"COM7",
			"COM8",
			"COM9",
			"LPT1",
			"LPT2",
			"LPT3",
			"LPT4",
			"LPT5",
			"LPT6",
			"LPT7",
			"LPT8",
			"LPT9",
			"COM¹",
			"COM²",
			"COM³",
			"LPT¹",
			"LPT²",
			"LPT³"
	);

	/**
	 * Characters no file name may contain. {@code /} and {@code \} are handled
	 * separately, so that a name containing one is reported as a path rather
	 * than as a bad character.
	 */
	private static final String FORBIDDEN_CHARACTERS = "<>:\"|?*";

	private static final Set<String> DIRECTORY_NAMES = Set.of(".", "..");

	private LayoutIdentifiers() {
		throw new IllegalStateException("Utility class");
	}

	/**
	 * {@return {@code true} when the identifier is one this framework reserves,
	 * otherwise {@code false}.}
	 *
	 * @param layoutIdentifier the identifier to test. Compared without regard
	 * to case.
	 */
	public static boolean isReserved(final String layoutIdentifier) {
		requireNonNull(layoutIdentifier, "layoutIdentifier");

		return RESERVED_LAYOUT_IDENTIFIERS.contains(
				layoutIdentifier.toUpperCase(Locale.ROOT)
		);
	}

	/**
	 * Checks that a pair of identifiers is usable.
	 *
	 * <p>Reserved identifiers are usable. {@link #findLayoutIdentifierProblem(String, String)}
	 * reports the same problems without throwing.</p>
	 *
	 * @param layoutIdentifier identifies the layout.
	 * @param codecIdentifier identifies the codec whose output is stored.
	 * @throws NullPointerException if either identifier is {@code null}, naming
	 * the one that was missing.
	 * @throws IllegalArgumentException if either identifier is blank, contains
	 * a path separator, is {@code .} or {@code ..}, holds one of
	 * {@code < > : " | ? *} or a control character, or ends with a space or a
	 * period, if the layout identifier is a device name, or if the two together
	 * exceed {@link #MAX_JOINED_LENGTH}.
	 */
	public static void requireValid(
			final @Nullable String layoutIdentifier,
			final @Nullable String codecIdentifier
	) {
		// 'throw' at the call site rather than inside 'ifPresent', so that null
		// analysis (Sonar's S2259) can see that neither identifier is null
		// after this returns.
		final Optional<LayoutIdentifierProblem> problem =
				findLayoutIdentifierProblem(layoutIdentifier, codecIdentifier);

		if (problem.isPresent()) {
			throw getException(problem.get());
		}
	}

	/**
	 * Checks that a layout identifier is usable.
	 *
	 * <p>This applies every rule {@link #requireValid} applies to the layout
	 * identifier, except the joined length, which needs a codec identifier.
	 * Reserved identifiers are usable. {@link #findLayoutIdentifierProblem(String)} reports the
	 * same problems without throwing.</p>
	 *
	 * @param layoutIdentifier identifies the layout.
	 * @throws NullPointerException if the identifier is {@code null}.
	 * @throws IllegalArgumentException if the identifier is blank, contains a
	 * path separator, is {@code .} or {@code ..}, holds one of
	 * {@code < > : " | ? *} or a control character, ends with a space or a
	 * period, or is a device name.
	 */
	public static void requireValid(
			final @Nullable String layoutIdentifier
	) {
		final Optional<LayoutIdentifierProblem> problem =
				findLayoutIdentifierProblem(layoutIdentifier);

		if (problem.isPresent()) {
			throw getException(problem.get());
		}
	}

	/**
	 * {@return why the layout identifier cannot be used, or an empty
	 * {@link Optional} when it can.}
	 *
	 * <p>This reports the problems {@link #requireValid} throws
	 * for, and never throws itself. A {@code null} identifier is reported as
	 * {@link LayoutIdentifierProblem.Rule#MISSING}.</p>
	 *
	 * @param layoutIdentifier identifies the layout.
	 */
	public static Optional<LayoutIdentifierProblem> findLayoutIdentifierProblem(
			final @Nullable String layoutIdentifier
	) {
		final LayoutIdentifierProblem nameProblem =
				findUsableNameProblem(layoutIdentifier, LAYOUT_IDENTIFIER);

		if (nameProblem != null) {
			return Optional.of(nameProblem);
		}

		// Non-null once its own check has passed.
		final String layout = requireNonNull(layoutIdentifier);

		return Optional.ofNullable(findDeviceNameProblem(layout));
	}

	/**
	 * {@return why the pair cannot be used, or an empty {@link Optional} when it
	 * can.}
	 *
	 * <p>This reports the problems {@link #requireValid} throws for, and never
	 * throws itself. A {@code null} identifier is reported as
	 * {@link LayoutIdentifierProblem.Rule#MISSING}. A reserved identifier is
	 * not a problem here. {@link #findUserLayoutProblem(String, String)} also
	 * reports it.</p>
	 *
	 * @param layoutIdentifier identifies the layout.
	 * @param codecIdentifier identifies the codec whose output is stored.
	 */
	public static Optional<LayoutIdentifierProblem> findLayoutIdentifierProblem(
			final @Nullable String layoutIdentifier,
			final @Nullable String codecIdentifier
	) {
		final LayoutIdentifierProblem layoutProblem =
				findUsableNameProblem(layoutIdentifier, LAYOUT_IDENTIFIER);

		if (layoutProblem != null) {
			return Optional.of(layoutProblem);
		}

		final LayoutIdentifierProblem codecProblem =
				findUsableNameProblem(codecIdentifier, CODEC_IDENTIFIER);

		if (codecProblem != null) {
			return Optional.of(codecProblem);
		}

		// Both are non-null once their own checks have passed.
		final String layout = requireNonNull(layoutIdentifier);
		final String codec = requireNonNull(codecIdentifier);

		final LayoutIdentifierProblem deviceProblem = findDeviceNameProblem(layout);

		if (deviceProblem != null) {
			return Optional.of(deviceProblem);
		}

		return Optional.ofNullable(findJoinedLengthProblem(layout, codec));
	}

	/**
	 * {@return why the pair cannot be used for a layout a user names, or an
	 * empty {@link Optional} when it can.}
	 *
	 * <p>This reports every problem {@link #findLayoutIdentifierProblem(String, String)}
	 * reports, and also reports a reserved layout identifier as
	 * {@link LayoutIdentifierProblem.Rule#RESERVED}.</p>
	 *
	 * @param layoutIdentifier identifies the layout the user named.
	 * @param codecIdentifier identifies the codec whose output is stored.
	 */
	public static Optional<LayoutIdentifierProblem> findUserLayoutProblem(
			final @Nullable String layoutIdentifier,
			final @Nullable String codecIdentifier
	) {
		final Optional<LayoutIdentifierProblem> problem =
				findLayoutIdentifierProblem(layoutIdentifier, codecIdentifier);

		// A null layoutIdentifier always reaches here with problem already
		// present - findProblem's own first check, findUsableNameProblem,
		// reports MISSING for it - so this can only ever be a non-null
		// identifier once problem.isPresent() is false.
		if (problem.isPresent()) {
			return problem;
		}

		return findReservedProblem(requireNonNull(layoutIdentifier));
	}

	/**
	 * {@return why the layout identifier cannot be used for a layout a user
	 * names, or an empty {@link Optional} when it can.}
	 *
	 * <p>This reports every problem
	 * {@link #findUserLayoutProblem(String, String)} reports, except
	 * {@link LayoutIdentifierProblem.Rule#TOO_LONG}, which needs a codec
	 * identifier.</p>
	 *
	 * @param layoutIdentifier identifies the layout the user named.
	 */
	public static Optional<LayoutIdentifierProblem> findUserLayoutProblem(
			final @Nullable String layoutIdentifier
	) {
		final LayoutIdentifierProblem nameProblem =
				findUsableNameProblem(layoutIdentifier, LAYOUT_IDENTIFIER);

		if (nameProblem != null) {
			return Optional.of(nameProblem);
		}

		// Non-null once its own check has passed.
		final String layout = requireNonNull(layoutIdentifier);

		final LayoutIdentifierProblem deviceProblem =
				findDeviceNameProblem(layout);

		if (deviceProblem != null) {
			return Optional.of(deviceProblem);
		}

		return findReservedProblem(layout);
	}

	/**
	 * {@return why the identifier is one this framework reserves, or an empty
	 * {@link Optional} when it is not.}
	 *
	 * <p>Shared by both {@code findUserLayoutProblem} overloads so the sentence
	 * a user reads for a reserved name is written once.</p>
	 *
	 * @param layoutIdentifier identifies the layout the user named.
	 */
	private static Optional<LayoutIdentifierProblem> findReservedProblem(
			final String layoutIdentifier
	) {
		if (!isReserved(layoutIdentifier)) {
			return Optional.empty();
		}

		return Optional.of(new LayoutIdentifierProblem(
				RESERVED,
				LAYOUT_IDENTIFIER,
				"layoutIdentifier must not be one this framework reserves, "
						+ "but was '" + layoutIdentifier + "'."
		));
	}

	/**
	 * {@return the exception a problem describes, for the caller to throw.}
	 *
	 * <p>A missing identifier is a {@link NullPointerException} naming the
	 * parameter. Every other problem is an {@link IllegalArgumentException}
	 * carrying the problem's own message.</p>
	 *
	 * @param problem the problem to describe.
	 */
	private static RuntimeException getException(
			final LayoutIdentifierProblem problem
	) {
		return problem.rule() == MISSING ?
				new NullPointerException(problem.message()) :
				new IllegalArgumentException(problem.message());
	}

	/**
	 * {@return why the identifier is not usable as part of a name, or {@code null}
	 * when it is.}
	 *
	 * @param identifier the identifier to check.
	 * @param parameter which identifier this is.
	 */
	private static @Nullable LayoutIdentifierProblem findUsableNameProblem(
			final @Nullable String identifier,
			final Parameter parameter
	) {
		final String parameterName = getName(parameter);

		if (identifier == null) {
			return new LayoutIdentifierProblem(MISSING, parameter, parameterName);
		}

		if (identifier.isBlank()) {
			return new LayoutIdentifierProblem(
					BLANK,
					parameter,
					parameterName + " must not be blank."
			);
		}

		if (identifier.indexOf('/') >= 0 || identifier.indexOf('\\') >= 0) {
			return new LayoutIdentifierProblem(
					PATH,
					parameter,
					parameterName + " must be one name rather than a path, but was '"
							+ identifier + "'."
			);
		}

		if (DIRECTORY_NAMES.contains(identifier)) {
			return new LayoutIdentifierProblem(
					DIRECTORY,
					parameter,
					parameterName + " must name a layout rather than a directory, but was '"
							+ identifier + "'."
			);
		}

		final LayoutIdentifierProblem characterProblem =
				findForbiddenCharacterProblem(identifier, parameter);

		if (characterProblem != null) {
			return characterProblem;
		}

		// Windows keeps neither: the shell and the interface drop a trailing space
		// or period, so the name asked for and the name stored are not the same
		// name. A leading period is fine, and is how a hidden file is written.
		final char lastCharacter = identifier.charAt(identifier.length() - 1);

		if (lastCharacter == ' ' || lastCharacter == '.') {
			return new LayoutIdentifierProblem(
					TRAILING_SPACE_OR_PERIOD,
					parameter,
					parameterName + " must not end with a space or a period, but was '"
							+ identifier + "'."
			);
		}

		return null;
	}

	/**
	 * {@return why the identifier holds a character no file name may hold, or
	 * {@code null} when it holds none.}
	 *
	 * @param identifier the identifier to check.
	 * @param parameter which identifier this is.
	 */
	private static @Nullable LayoutIdentifierProblem findForbiddenCharacterProblem(
			final String identifier,
			final Parameter parameter
	) {
		for (int index = 0; index < identifier.length(); index++) {
			final char character = identifier.charAt(index);

			// Everything below a space is a control character, which Windows
			// rejects outright and a zero byte ends a POSIX name early.
			if (character >= ' ' && FORBIDDEN_CHARACTERS.indexOf(character) < 0) {
				continue;
			}

			final String description = character < ' ' ?
					"the character with code " + (int) character :
					"'" + character + "'";

			return new LayoutIdentifierProblem(
					FORBIDDEN_CHARACTER,
					parameter,
					getName(parameter) + " must not contain " + description
							+ ", but has one at index " + index + "."
			);
		}

		return null;
	}

	/**
	 * {@return why the identifier names a device, or {@code null} when it does not.}
	 *
	 * @param layoutIdentifier the identifier to check.
	 */
	private static @Nullable LayoutIdentifierProblem findDeviceNameProblem(
			final String layoutIdentifier
	) {
		final int firstDot = layoutIdentifier.indexOf('.');

		final String baseName = firstDot < 0 ?
				layoutIdentifier :
				layoutIdentifier.substring(0, firstDot);

		if (!RESERVED_DEVICE_NAMES.contains(baseName.toUpperCase(Locale.ROOT))) {
			return null;
		}

		return new LayoutIdentifierProblem(
				DEVICE_NAME,
				LAYOUT_IDENTIFIER,
				"layoutIdentifier must not be a name reserved for a device, but was '"
						+ layoutIdentifier + "'."
		);
	}

	/**
	 * {@return why the two identifiers are too long together, or {@code null} when
	 * they are not.}
	 *
	 * @param layoutIdentifier identifies the layout.
	 * @param codecIdentifier identifies the codec whose output is stored.
	 */
	private static @Nullable LayoutIdentifierProblem findJoinedLengthProblem(
			final String layoutIdentifier,
			final String codecIdentifier
	) {
		// The two arrive as one path component joined by a '.', so what has to
		// fit is both of them plus that separator.
		final int joinedLength =
				layoutIdentifier.length() + 1 + codecIdentifier.length();

		if (joinedLength <= MAX_JOINED_LENGTH) {
			return null;
		}

		return new LayoutIdentifierProblem(
				TOO_LONG,
				BOTH,
				"layoutIdentifier and codecIdentifier must take at most "
						+ MAX_JOINED_LENGTH + " characters together, but '"
						+ layoutIdentifier + "' and '" + codecIdentifier
						+ "' take " + joinedLength + "."
		);
	}

	/**
	 * {@return the parameter's name, as a message naming it should spell it.}
	 *
	 * @param parameter the parameter to name.
	 */
	private static String getName(final Parameter parameter) {
		return parameter == CODEC_IDENTIFIER ?
				"codecIdentifier" :
				"layoutIdentifier";
	}
}
