package software.coley.bentofx.persistence.model;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Saved state of all the roots of a layout, and what is inside them.
 *
 * @param version
 * 		Version of the format the snapshot is in.
 * @param roots
 * 		Roots in the layout.
 *
 * @author Matt Coley
 */
public record LayoutSnapshot(FormatVersion version, List<RootData> roots) {
	/**
	 * @throws IllegalArgumentException
	 * 		When an identifier is used more than once.
	 */
	public LayoutSnapshot {
		ModelChecks.required(version, "version");
		roots = ModelChecks.copy(roots, "roots");

		Set<String> seen = new HashSet<>();
		for (RootData root : roots)
			ModelChecks.collectIdentifiers(root.branch(), seen);
	}
}
