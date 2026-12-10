package software.coley.bentofx.persistence.core.api.storage;

import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Function;

/**
 * The default directory for the data that {@link LayoutStorage}
 * implementations keep on the same machine as which the application is running.
 *
 * <p>The directory is {@code <user.home>/.bentofx} unless a home directory is
 * configured. A namespace can also be configured, which is a subdirectory that
 * keeps one application's data apart from another's.</p>
 *
 * <p>Each setting can be given as a system property or as an environment
 * variable, and a system property takes precedence. Both are read on every
 * call, so a setting applies to storage opened after it is made, and not to
 * storage already open.</p>
 *
 * @author Phil Bryant
 */
public final class LocalLayoutStorageDirectory {

	/**
	 * System property naming the home directory. When it is not set,
	 * {@value #HOME_DIRECTORY_ENV_VARIABLE} is used, and when neither is set,
	 * the home directory is {@code <user.home>/.bentofx}.
	 */
	public static final String HOME_DIRECTORY_PROPERTY =
			"bentofx.persistence.home";

	/**
	 * Environment variable naming the home directory, used when
	 * {@value #HOME_DIRECTORY_PROPERTY} is not set.
	 */
	public static final String HOME_DIRECTORY_ENV_VARIABLE =
			"BENTOFX_PERSISTENCE_HOME";

	/**
	 * System property naming the namespace, a subdirectory of the home
	 * directory. When it is not set, {@value #NAMESPACE_ENV_VARIABLE} is used,
	 * and when neither is set, data is kept directly in the home directory.
	 */
	public static final String NAMESPACE_PROPERTY =
			"bentofx.persistence.namespace";

	/**
	 * Environment variable naming the namespace, used when
	 * {@value #NAMESPACE_PROPERTY} is not set.
	 */
	public static final String NAMESPACE_ENV_VARIABLE =
			"BENTOFX_PERSISTENCE_NAMESPACE";

	/**
	 * The name of the default home directory within {@code user.home}.
	 */
	public static final String BENTOFX_DIRECTORY_NAME = ".bentofx";

	/**
	 * The system property the default home directory is resolved from.
	 */
	public static final String USER_HOME_PROPERTY = "user.home";

	private LocalLayoutStorageDirectory() {
		throw new IllegalStateException("Utility class");
	}

	/**
	 * {@return the absolute, normalized directory that locally kept layout data
	 * should be stored in.}
	 *
	 * <p>This is the home directory, followed by the namespace when one is
	 * set.</p>
	 *
	 * @throws IllegalArgumentException
	 * 		when the namespace is not usable as a
	 * 		layout identifier a usernames, as
	 *        {@link LayoutIdentifiers#findUserLayoutProblem(String)} defines.
	 */
	public static Path resolveBentoFxHome() {
		final String homeOverride = readSetting(
				HOME_DIRECTORY_PROPERTY,
				HOME_DIRECTORY_ENV_VARIABLE
		);

		final Path home = homeOverride != null
				? Path.of(homeOverride)
				: Path.of(
				System.getProperty(
						USER_HOME_PROPERTY
				),
				BENTOFX_DIRECTORY_NAME
		);

		final String namespace = readSetting(
				NAMESPACE_PROPERTY,
				NAMESPACE_ENV_VARIABLE
		);

		final Path bentoFxHome = namespace != null && !namespace.isBlank()
				? home.resolve(requireUsableNamespace(namespace))
				: home;

		return bentoFxHome.toAbsolutePath().normalize();
	}

	/**
	 * {@return the value of {@code systemProperty}, or
	 * {@code environmentVariable} when the property is not set, or
	 * {@code null} when neither is.}
	 *
	 * @param systemProperty
	 * 		the system property to check first.
	 * @param environmentVariable
	 * 		the environment variable to fall back to.
	 */
	static @Nullable String readSetting(
			final String systemProperty,
			final String environmentVariable
	) {
		return readSetting(
				systemProperty,
				environmentVariable,
				System::getenv
		);
	}

	/**
	 * {@return the value of {@code systemProperty}, or {@code envLookup}'s
	 * response for {@code environmentVariable} when the property is not set,
	 * or {@code null} when neither is.}
	 *
	 * @param systemProperty
	 * 		the system property to check first.
	 * @param environmentVariable
	 * 		the environment variable name to pass to {@code envLookup}.
	 * @param envLookup
	 * 		the function that resolves environment variable names to values.
	 */
	static @Nullable String readSetting(
			final String systemProperty,
			final String environmentVariable,
			final Function<String, @Nullable String> envLookup
	) {
		final String propertyValue = System.getProperty(systemProperty);
		return propertyValue != null
				? propertyValue
				: envLookup.apply(environmentVariable);
	}

	/**
	 * Sets {@value #HOME_DIRECTORY_PROPERTY}, a typed alternative to calling
	 * {@link System#setProperty} directly.
	 *
	 * @param home the home directory, in place of {@code <user.home>/.bentofx}.
	 */
	public static void configureHome(final Path home) {
		System.setProperty(
				HOME_DIRECTORY_PROPERTY,
				Objects.requireNonNull(home, "home").toString()
		);
	}

	/**
	 * Sets {@value #NAMESPACE_PROPERTY}, a typed alternative to calling
	 * {@link System#setProperty} directly.
	 *
	 * @param namespace
	 * 		the subdirectory of the home directory to keep this
	 * 		application's data in.
	 *
	 * @throws IllegalArgumentException when {@code namespace} is not usable as
	 * a user-named layout identifier, as
	 * {@link LayoutIdentifiers#findUserLayoutProblem(String)} defines.
	 */
	public static void configureNamespace(final String namespace) {
		System.setProperty(
				NAMESPACE_PROPERTY,
				requireUsableNamespace(
						Objects.requireNonNull(namespace, "namespace")
				)
		);
	}

	/**
	 * {@return {@code namespace}, unchanged, once it has been confirmed usable.}
	 *
	 * <p>A namespace must satisfy the same rules as a user-named
	 * layout identifier.</p>
	 *
	 * @param namespace
	 * 		the value to check.
	 *
	 * @throws IllegalArgumentException
	 * 		when {@code namespace} cannot name a
	 * 		single directory.
	 */
	private static String requireUsableNamespace(final String namespace) {
		LayoutIdentifiers.findUserLayoutProblem(namespace).ifPresent(problem -> {
			throw new IllegalArgumentException(
					NAMESPACE_PROPERTY + " must be usable as a directory name (violated "
							+ problem.rule() + "), but was '" + namespace + "'."
			);
		});

		return namespace;
	}
}
