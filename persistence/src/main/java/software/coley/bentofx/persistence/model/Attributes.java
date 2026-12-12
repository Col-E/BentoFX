package software.coley.bentofx.persistence.model;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Extra data an application stores on an item of the layout, through the persistence hooks.
 *
 * @author Matt Coley
 */
public final class Attributes {
	private static final Attributes EMPTY = new Attributes(Map.of());
	private final Map<String, Object> values;

	private Attributes(Map<String, Object> values) {
		this.values = values;
	}

	/**
	 * @return Attributes with no entries.
	 */
	public static Attributes empty() {
		return EMPTY;
	}

	/**
	 * @param values
	 * 		Entries to copy.
	 *
	 * @return Attributes of the given entries.
	 *
	 * @throws IllegalArgumentException
	 * 		When a value is of an unsupported type, or {@code null}.
	 */
	public static Attributes of(Map<String, ?> values) {
		Builder builder = builder();
		values.forEach(builder::put);
		return builder.build();
	}

	/**
	 * @return A new builder.
	 */
	public static Builder builder() {
		return new Builder();
	}

	/**
	 * @return {@code true} when there are no entries.
	 */
	public boolean isEmpty() {
		return values.isEmpty();
	}

	/**
	 * @return Number of entries.
	 */
	public int size() {
		return values.size();
	}

	/**
	 * @param key
	 * 		Entry key.
	 *
	 * @return {@code true} when there is an entry for the key.
	 */
	public boolean containsKey(String key) {
		return values.containsKey(key);
	}

	/**
	 * @return Unmodifiable view of the entries, in the order they were added.
	 */
	public Map<String, Object> asMap() {
		return values;
	}

	/**
	 * @param key
	 * 		Entry key.
	 *
	 * @return The normalized value: a {@link String}, {@link Boolean}, {@link Long}, {@link Double},
	 * unmodifiable {@link List} or unmodifiable {@link Map}. {@code null} when there is no entry.
	 */
	public @Nullable Object get(String key) {
		return values.get(key);
	}

	/**
	 * @param key
	 * 		Entry key.
	 * @param defaultValue
	 * 		Value to give when there is no entry, or it is not a string.
	 *
	 * @return The string.
	 */
	public String getString(String key, String defaultValue) {
		return values.get(key) instanceof String string ? string : defaultValue;
	}

	/**
	 * @param key
	 * 		Entry key.
	 * @param defaultValue
	 * 		Value to give when there is no entry, or it is not a boolean.
	 *
	 * @return The boolean.
	 */
	public boolean getBoolean(String key, boolean defaultValue) {
		return values.get(key) instanceof Boolean bool ? bool : defaultValue;
	}

	/**
	 * @param key
	 * 		Entry key.
	 * @param defaultValue
	 * 		Value to give when there is no entry, it is not a number, or it is not a whole number that fits in a {@code long}.
	 *
	 * @return The number as a {@code long}. A {@link Double} with a whole value is accepted.
	 */
	public long getLong(String key, long defaultValue) {
		return switch (values.get(key)) {
			case Long number -> number;
			case Double number when number == Math.rint(number) && Math.abs(number) < 0x1p63 -> number.longValue();
			case null, default -> defaultValue;
		};
	}

	/**
	 * @param key
	 * 		Entry key.
	 * @param defaultValue
	 * 		Value to give when there is no entry, it is not a number, or it is not a whole number that fits in an {@code int}.
	 *
	 * @return The number as an {@code int}. A {@link Double} with a whole value is accepted.
	 */
	public int getInt(String key, int defaultValue) {
		long value = getLong(key, Long.MIN_VALUE);
		return value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE ? (int) value : defaultValue;
	}

	/**
	 * @param key
	 * 		Entry key.
	 * @param defaultValue
	 * 		Value to give when there is no entry, or it is not a number.
	 *
	 * @return The number as a {@code double}.
	 */
	public double getDouble(String key, double defaultValue) {
		return switch (values.get(key)) {
			case Long number -> number.doubleValue();
			case Double number -> number;
			case null, default -> defaultValue;
		};
	}

	@Override
	public boolean equals(Object o) {
		return this == o || (o instanceof Attributes other && values.equals(other.values));
	}

	@Override
	public int hashCode() {
		return values.hashCode();
	}

	@Override
	public String toString() {
		return values.toString();
	}

	/**
	 * @return Normalized unmodifiable copy of the value.
	 *
	 * @throws IllegalArgumentException
	 * 		When the value, or something inside it, is not supported.
	 */
	private static Object normalize(@Nullable Object value, String path) {
		return switch (value) {
			case null -> throw new IllegalArgumentException("Attribute value must not be null: " + path);
			case String string -> string;
			case Boolean bool -> bool;
			case Byte number -> number.longValue();
			case Short number -> number.longValue();
			case Integer number -> number.longValue();
			case Long number -> number;
			case Float number -> normalizeDouble(number.doubleValue(), path);
			case Double number -> normalizeDouble(number, path);
			case List<?> list -> {
				List<Object> copy = new ArrayList<>(list.size());
				for (int i = 0; i < list.size(); i++)
					copy.add(normalize(list.get(i), path + "[" + i + "]"));
				yield Collections.unmodifiableList(copy);
			}
			case Map<?, ?> map -> {
				Map<String, Object> copy = new LinkedHashMap<>();
				for (Map.Entry<?, ?> entry : map.entrySet()) {
					if (!(entry.getKey() instanceof String key))
						throw new IllegalArgumentException("Attribute map keys must be strings: " + path + " has " + entry.getKey());
					copy.put(key, normalize(entry.getValue(), path + "." + key));
				}
				yield Collections.unmodifiableMap(copy);
			}
			default -> throw new IllegalArgumentException("Unsupported attribute value type "
					+ value.getClass().getName() + ": " + path);
		};
	}

	/**
	 * @param value
	 * 		Number to normalize.
	 * @param path
	 * 		Path to the number, for error messages.
	 *
	 * @return The number as a {@link Double}.
	 *
	 * @throws IllegalArgumentException
	 * 		When the number is not finite.
	 */
	private static Double normalizeDouble(double value, String path) {
		if (!Double.isFinite(value))
			throw new IllegalArgumentException("Attribute number must be finite: " + path);
		return value;
	}

	/**
	 * Builder for {@link Attributes}.
	 */
	public static final class Builder {
		private final Map<String, Object> values = new LinkedHashMap<>();

		private Builder() {}

		/**
		 * Adds an entry, replacing any entry with the same key.
		 *
		 * @param key
		 * 		Entry key.
		 * @param value
		 * 		Entry value, see {@link Attributes} for what is supported.
		 *
		 * @return Self.
		 *
		 * @throws IllegalArgumentException
		 * 		When the value is of an unsupported type, or {@code null}.
		 */
		public Builder put(String key, @Nullable Object value) {
			values.put(key, normalize(value, key));
			return this;
		}

		/**
		 * @return The attributes built from the entries added so far.
		 */
		public Attributes build() {
			if (values.isEmpty())
				return EMPTY;
			return new Attributes(Collections.unmodifiableMap(new LinkedHashMap<>(values)));
		}
	}
}
