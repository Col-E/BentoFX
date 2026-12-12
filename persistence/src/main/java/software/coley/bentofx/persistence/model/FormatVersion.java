package software.coley.bentofx.persistence.model;

/**
 * Version of the layout file format.
 *
 * @param major
 * 		Major version, incremented for breaking changes.
 * @param minor
 * 		Minor version, incremented for additions.
 *
 * @author Matt Coley
 */
public record FormatVersion(int major, int minor) {
	/** The version that is written by this library. */
	public static final FormatVersion CURRENT = new FormatVersion(1, 0);

	/**
	 * @throws IllegalArgumentException
	 * 		When either number is negative.
	 */
	public FormatVersion {
		if (major < 0 || minor < 0)
			throw new IllegalArgumentException("Version numbers must not be negative: " + major + "." + minor);
	}

	/**
	 * @param file
	 * 		Version found in a file.
	 *
	 * @return {@code true} when this library can read a file of the given version.
	 */
	public boolean isReadable(FormatVersion file) {
		return file.major == major;
	}

	@Override
	public String toString() {
		return major + "." + minor;
	}
}
