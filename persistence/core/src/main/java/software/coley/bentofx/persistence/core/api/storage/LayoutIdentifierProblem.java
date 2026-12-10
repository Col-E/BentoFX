package software.coley.bentofx.persistence.core.api.storage;

import java.util.Objects;

/**
 * Describes why a pair of layout identifiers cannot be used.
 *
 * <p>{@link #rule()} identifies the rule that was broken, for describing the
 * problem in an application's own words. {@link #message()} is a description
 * ready to show.</p>
 *
 * @param rule which rule the identifiers broke.
 * @param parameter which of the two identifiers broke it.
 * @param message the framework's description of the problem, ready to show.
 *
 * @author Phil Bryant
 */
public record LayoutIdentifierProblem(
		Rule rule,
		Parameter parameter,
		String message
) {

	/**
	 * Constructor.
	 * @param rule which rule the identifiers broke.
	 * @param parameter which of the two identifiers broke it.
	 * @param message the framework's description of the problem.
	 */
	public LayoutIdentifierProblem {
		Objects.requireNonNull(rule, "rule");
		Objects.requireNonNull(parameter, "parameter");
		Objects.requireNonNull(message, "message");
	}

	/**
	 * The rules a pair of layout identifiers has to satisfy.
	 *
	 * <p>Later versions may add rules.</p>
	 */
	public enum Rule {

		/** The identifier was {@code null}. */
		MISSING,

		/** The identifier was empty or only whitespace. */
		BLANK,

		/** The identifier held a path separator. */
		PATH,

		/** The identifier was {@code .} or {@code ..}. */
		DIRECTORY,

		/**
		 * The identifier held one of {@code < > : " | ? *}, or a control
		 * character.
		 */
		FORBIDDEN_CHARACTER,

		/** The identifier ended with a space or a period. */
		TRAILING_SPACE_OR_PERIOD,

		/**
		 * The layout identifier is a device name, such as {@code NUL} or
		 * {@code COM1}.
		 */
		DEVICE_NAME,

		/**
		 * The layout identifier is one this framework reserves, such as
		 * {@link LayoutIdentifiers#SESSION_LAYOUT_IDENTIFIER}. Reported only by
		 * {@link LayoutIdentifiers#findUserLayoutProblem}.
		 */
		RESERVED,

		/**
		 * The two identifiers together exceed
		 * {@link LayoutIdentifiers#MAX_JOINED_LENGTH}. Reported with
		 * {@link Parameter#BOTH}.
		 */
		TOO_LONG
	}

	/**
	 * Which identifier a rule was applied to.
	 */
	public enum Parameter {

		/** The identifier naming the layout. */
		LAYOUT_IDENTIFIER,

		/** The identifier naming the codec whose output is stored. */
		CODEC_IDENTIFIER,

		/** Both, for a rule about the pair rather than about either one. */
		BOTH
	}
}
