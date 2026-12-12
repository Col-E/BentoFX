package software.coley.bentofx.persistence.gson;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.persistence.LayoutPersistenceException;

import java.util.ArrayList;
import java.util.List;

/**
 * A JSON object being read. It knows where it is in the file, so that every problem can self=report a location
 * (Example: {@code roots[0].children[1].side}).
 * <p>
 * A key that is missing, or {@code null}, is absent.
 * A key that is there with the wrong type is an error, since silently ignoring it would load a layout different from the one in the file.
 *
 * @author Matt Coley
 */
final class JsonObj {
	private final JsonObject json;
	private final String path;

	JsonObj(JsonElement element, String path) throws LayoutPersistenceException {
		if (!element.isJsonObject())
			throw new LayoutPersistenceException(path + ": expected an object");

		this.json = element.getAsJsonObject();
		this.path = path;
	}

	/**
	 * @return Path to this object in the JSON file.
	 */
	String path() {
		return path;
	}

	/**
	 * @param key
	 * 		Key to append.
	 *
	 * @return {@link #path()} + the given key.
	 */
	String path(String key) {
		return path + "." + key;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 * @param message
	 * 		Message to describe the problem.
	 *
	 * @return A new exception with the path to this described element, and the given message.
	 */
	LayoutPersistenceException error(String key, String message) {
		return new LayoutPersistenceException(path(key) + ": " + message);
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return The element for a key that is any kind of JSON value, or {@code null} when absent.
	 */
	private @Nullable JsonElement element(String key) {
		JsonElement element = json.get(key);
		return element == null || element.isJsonNull() ? null : element;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return {@code true} when the key is present and not {@code null}.
	 */
	boolean has(String key) {
		return element(key) != null;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return String value of the item.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is missing or not a string.
	 */
	String requiredString(String key) throws LayoutPersistenceException {
		String value = string(key);
		if (value == null)
			throw error(key, "missing");
		return value;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return String value of the item, or {@code null} when the key is missing or {@code null}.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is present but not a string.
	 */
	@Nullable String string(String key) throws LayoutPersistenceException {
		JsonElement element = element(key);
		if (element == null)
			return null;
		if (!(element instanceof JsonPrimitive primitive) || !primitive.isString())
			throw error(key, "expected a string");
		return primitive.getAsString();
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return Boolean value of the item, or {@code null} when the key is missing or {@code null}.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is present but not a boolean.
	 */
	@Nullable Boolean bool(String key) throws LayoutPersistenceException {
		JsonElement element = element(key);
		if (element == null)
			return null;
		if (!(element instanceof JsonPrimitive primitive) || !primitive.isBoolean())
			throw error(key, "expected true or false");
		return primitive.getAsBoolean();
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return Boolean value of the item.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is missing or not a boolean.
	 */
	boolean requiredBool(String key) throws LayoutPersistenceException {
		Boolean value = bool(key);
		if (value == null)
			throw error(key, "missing");
		return value;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return Number value of the item, or {@code null} when the key is missing or {@code null}.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is present but not a number.
	 */
	@Nullable Double number(String key) throws LayoutPersistenceException {
		JsonElement element = element(key);
		if (element == null)
			return null;
		return number(element, path(key));
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return Number value of the item.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is missing or not a number.
	 */
	double requiredNumber(String key) throws LayoutPersistenceException {
		Double value = number(key);
		if (value == null)
			throw error(key, "missing");
		return value;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return Integer value of the item, or {@code null} when the key is missing or {@code null}.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is present but not a number, or not a whole number.
	 */
	@Nullable Integer integer(String key) throws LayoutPersistenceException {
		JsonElement element = element(key);
		if (element == null)
			return null;
		return integer(element, path(key));
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return Integer value of the item.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is missing, not a number, or not a whole number.
	 */
	int requiredInteger(String key) throws LayoutPersistenceException {
		Integer value = integer(key);
		if (value == null)
			throw error(key, "missing");
		return value;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return The object for a key that is a JSON object, or {@code null} when absent.
	 */
	@Nullable JsonObj object(String key) throws LayoutPersistenceException {
		JsonElement element = element(key);
		return element == null ? null : new JsonObj(element, path(key));
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return The object for a key that is a JSON object.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is missing or not an object.
	 */
	JsonObj requiredObject(String key) throws LayoutPersistenceException {
		JsonObj value = object(key);
		if (value == null)
			throw error(key, "missing");
		return value;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return The objects in an array, or {@code null} when there is no such key.
	 */
	@Nullable List<JsonObj> objects(String key) throws LayoutPersistenceException {
		JsonArray array = array(key);
		if (array == null)
			return null;

		List<JsonObj> list = new ArrayList<>(array.size());
		for (int i = 0; i < array.size(); i++)
			list.add(new JsonObj(array.get(i), path(key) + "[" + i + "]"));

		return list;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return The objects in an array.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is missing or not an array.
	 */
	List<JsonObj> requiredObjects(String key) throws LayoutPersistenceException {
		List<JsonObj> list = objects(key);
		if (list == null)
			throw error(key, "missing");
		return list;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return The numbers in an array, or {@code null} when there is no such key.
	 */
	@Nullable List<Double> numbers(String key) throws LayoutPersistenceException {
		JsonArray array = array(key);
		if (array == null)
			return null;
		List<Double> list = new ArrayList<>(array.size());
		for (int i = 0; i < array.size(); i++)
			list.add(number(array.get(i), path(key) + "[" + i + "]"));
		return list;
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 * @param type
	 * 		Enum type to read.
	 * @param <E>
	 * 		Enum type.
	 *
	 * @return The enum value of the item, or {@code null} when the key is missing or {@code null}.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is missing or not an enum value of the given type.
	 */
	<E extends Enum<E>> @Nullable E enumValue(String key, Class<E> type) throws LayoutPersistenceException {
		String name = string(key);
		if (name == null)
			return null;
		try {
			return Enum.valueOf(type, name);
		} catch (IllegalArgumentException e) {
			throw error(key, "unknown value '" + name + "', expected one of " + List.of(type.getEnumConstants()));
		}
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return The element for a key that is any kind of JSON value, or {@code null} when absent.
	 */
	@Nullable JsonElement raw(String key) {
		return element(key);
	}

	/**
	 * @param key
	 * 		Element sub-key within this object.
	 *
	 * @return The array for a key that is a JSON array, or {@code null} when absent.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the key is present but not an array.
	 */
	private @Nullable JsonArray array(String key) throws LayoutPersistenceException {
		JsonElement element = element(key);
		if (element == null)
			return null;
		if (!element.isJsonArray())
			throw error(key, "expected an array");
		return element.getAsJsonArray();
	}

	/**
	 * @param element
	 * 		Element that is expected to be a number.
	 * @param path
	 * 		Path to the element, for error messages.
	 *
	 * @return The element as a {@code double}.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the element is not a number.
	 */
	private static double number(JsonElement element, String path) throws LayoutPersistenceException {
		if (!(element instanceof JsonPrimitive primitive) || !primitive.isNumber())
			throw new LayoutPersistenceException(path + ": expected a number");
		return primitive.getAsDouble();
	}

	/**
	 * @param element
	 * 		Element that is expected to be a number.
	 * @param path
	 * 		Path to the element, for error messages.
	 *
	 * @return The element as an {@code int}.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the element is not a number, or not a whole number.
	 */
	private static int integer(JsonElement element, String path) throws LayoutPersistenceException {
		if (!(element instanceof JsonPrimitive primitive) || !primitive.isNumber())
			throw new LayoutPersistenceException(path + ": expected a number");
		try {
			return primitive.getAsBigDecimal().intValueExact();
		} catch (ArithmeticException | NumberFormatException e) {
			throw new LayoutPersistenceException(path + ": expected a whole number: " + primitive.getAsString());
		}
	}
}