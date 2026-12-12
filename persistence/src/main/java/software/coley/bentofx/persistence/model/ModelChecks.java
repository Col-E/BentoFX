package software.coley.bentofx.persistence.model;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Validation utilities shared by model records.
 *
 * @author Matt Coley
 */
public final class ModelChecks {
	private ModelChecks() {}

	/**
	 * @param id
	 * 		Identifier to check.
	 *
	 * @return The identifier.
	 *
	 * @throws IllegalArgumentException
	 * 		When blank.
	 */
	public static String identifier(@Nullable String id) {
		if (id == null)
			throw new IllegalArgumentException("Identifier must not be null");
		if (id.isBlank())
			throw new IllegalArgumentException("Identifier must not be blank");
		return id;
	}

	/**
	 * @param value
	 * 		Value to check.
	 * @param name
	 * 		Element name for error messages.
	 *
	 * @return The value.
	 *
	 * @throws IllegalArgumentException
	 * 		When {@code null}.
	 */
	public static <T> T required(@Nullable T value, String name) {
		if (value == null)
			throw new IllegalArgumentException(name + " must not be null");
		return value;
	}

	/**
	 * @param value
	 * 		Number to check.
	 * @param name
	 * 		Element name for error messages.
	 *
	 * @return The value.
	 *
	 * @throws IllegalArgumentException
	 * 		When it is not a finite number.
	 */
	public static double finite(double value, String name) {
		if (!Double.isFinite(value))
			throw new IllegalArgumentException(name + " must be finite: " + value);
		return value;
	}

	/**
	 * @param value
	 * 		Number to check.
	 * @param name
	 * 		Element name for error messages.
	 *
	 * @return The value.
	 *
	 * @throws IllegalArgumentException
	 * 		When it is not a finite number, or is negative.
	 */
	public static double nonNegative(double value, String name) {
		if (!Double.isFinite(value) || value < 0)
			throw new IllegalArgumentException(name + " must be finite and not negative: " + value);
		return value;
	}

	/**
	 * @param value
	 * 		Number to check, or {@code null} when absent.
	 * @param name
	 * 		Element name for error messages.
	 *
	 * @return The value, or {@code null} when absent.
	 *
	 * @throws IllegalArgumentException
	 * 		When present, and not a finite number that is not negative.
	 */
	public static @Nullable Double nonNegative(@Nullable Double value, String name) {
		if (value != null)
			nonNegative(value.doubleValue(), name);
		return value;
	}

	/**
	 * @param list
	 * 		List to copy.
	 * @param name
	 * 		Element name for error messages.
	 *
	 * @return An unmodifiable copy.
	 *
	 * @throws IllegalArgumentException
	 * 		When the list holds {@code null}.
	 */
	public static <T> List<T> copy(@Nullable List<@Nullable T> list, String name) {
		if (list == null)
			throw new IllegalArgumentException(name + " must not be null");
		for (T item : list)
			if (item == null)
				throw new IllegalArgumentException(name + " must not hold null");
		return List.copyOf(list);
	}

	/**
	 * @param list
	 * 		List of fractions, or {@code null} when absent.
	 * @param name
	 * 		Element name for error messages.
	 *
	 * @return The list of fractions as an unmodifiable copy, or {@code null} when absent.
	 *
	 * @throws IllegalArgumentException
	 * 		When any value is not within {@code 0} to {@code 1}.
	 */
	public static @Nullable List<Double> fractions(@Nullable List<Double> list, String name) {
		if (list == null)
			return null;
		List<Double> copy = new ArrayList<>(copy(list, name));
		for (double fraction : copy)
			if (!(fraction >= 0 && fraction <= 1))
				throw new IllegalArgumentException(name + " must be within 0 to 1: " + fraction);
		return List.copyOf(copy);
	}

	/**
	 * Adds the identifier to the set.
	 *
	 * @param seen
	 * 		Set of identifiers already seen.
	 * @param id
	 * 		The identifier to add.
	 *
	 * @throws IllegalArgumentException
	 * 		When the set already holds the identifier.
	 */
	public static void unique(Set<String> seen, String id) {
		if (!seen.add(id))
			throw new IllegalArgumentException("Identifier is used more than once: " + id);
	}

	/**
	 * Adds the identifiers of the container and everything inside it to the set.
	 *
	 * @param child
	 * 		The container to collect identifiers from.
	 * @param seen
	 * 		The set to add identifiers to.
	 */
	public static void collectIdentifiers(ChildData child, Set<String> seen) {
		unique(seen, child.id());
		switch (child) {
			case BranchData branch -> branch.children().forEach(c -> collectIdentifiers(c, seen));
			case LeafData leaf -> leaf.dockables().forEach(d -> unique(seen, d.id()));
		}
	}
}
