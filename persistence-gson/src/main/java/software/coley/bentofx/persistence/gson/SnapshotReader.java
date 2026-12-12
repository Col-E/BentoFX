package software.coley.bentofx.persistence.gson;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import javafx.geometry.Orientation;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import software.coley.bentofx.persistence.LayoutPersistenceException;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.ChildData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.FormatVersion;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.model.RootData;
import software.coley.bentofx.persistence.model.WindowData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Binds a parsed JSON tree to a {@link LayoutSnapshot}.
 *
 * @author Matt Coley
 */
public final class SnapshotReader {
	private SnapshotReader() {}

	/**
	 * @param json
	 * 		Parsed JSON tree.
	 *
	 * @return Snapshot of the layout.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the JSON is missing required fields, or has invalid values.
	 */
	public static LayoutSnapshot read(JsonElement json) throws LayoutPersistenceException {
		JsonObj top = new JsonObj(json, "$");

		// Check the version before binding the rest, we can't trust an older (or future)
		// versioned file will have the same structure.
		JsonObj versionJson = top.requiredObject("version");
		FormatVersion version = build(versionJson.path(),
				() -> new FormatVersion(versionJson.requiredInteger("major"), versionJson.requiredInteger("minor")));
		if (!FormatVersion.CURRENT.isReadable(version))
			throw new LayoutPersistenceException("Unsupported layout format version " + version
					+ ", this reads major version " + FormatVersion.CURRENT.major());

		// Read roots, which are the top level of the layout.
		// Everything else is nested inside them.
		List<RootData> roots = new ArrayList<>();
		for (JsonObj rootJson : top.requiredObjects("roots"))
			roots.add(readRoot(rootJson));
		return build("$", () -> new LayoutSnapshot(version, roots));
	}

	/**
	 * @param json
	 * 		Object representing a root.
	 *
	 * @return The root data.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the root is missing required fields, or has invalid values.
	 */
	private static RootData readRoot(JsonObj json) throws LayoutPersistenceException {
		BranchData branch = readBranch(json);
		JsonObj windowJson = json.object("window");
		WindowData window = windowJson == null ? null : readWindow(windowJson);
		return build(json.path(), () -> new RootData(branch, window));
	}

	/**
	 * @param json
	 * 		Object representing a window.
	 *
	 * @return The window data.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the window is missing required fields, or has invalid values.
	 */
	private static WindowData readWindow(JsonObj json) throws LayoutPersistenceException {
		JsonObj screenJson = json.object("screenBounds");
		Rectangle2D screen = null;
		if (screenJson != null) {
			double x = screenJson.requiredNumber("x");
			double y = screenJson.requiredNumber("y");
			double width = screenJson.requiredNumber("width");
			double height = screenJson.requiredNumber("height");
			screen = build(screenJson.path(), () -> new Rectangle2D(x, y, width, height));
		}
		Rectangle2D screenBounds = screen;
		double x = json.requiredNumber("x");
		double y = json.requiredNumber("y");
		double width = json.requiredNumber("width");
		double height = json.requiredNumber("height");
		boolean maximized = json.requiredBool("maximized");
		return build(json.path(), () -> new WindowData(x, y, width, height, maximized, screenBounds));
	}

	/**
	 * @param json
	 * 		Object representing a child, which is either a branch or a leaf.
	 *
	 * @return The child data.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the child is missing required fields, or has invalid values.
	 * @see #readBranch(JsonObj)
	 * @see #readLeaf(JsonObj)
	 */
	private static ChildData readChild(JsonObj json) throws LayoutPersistenceException {
		String type = json.requiredString("type");
		return switch (type) {
			case "branch" -> readBranch(json);
			case "leaf" -> readLeaf(json);
			default -> throw json.error("type", "unknown type '" + type + "', expected 'branch' or 'leaf'");
		};
	}

	/**
	 * @param json
	 * 		Object representing a branch.
	 *
	 * @return The branch data.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the branch is missing required fields, or has invalid values.
	 */
	private static BranchData readBranch(JsonObj json) throws LayoutPersistenceException {
		String id = json.requiredString("id");
		Orientation orientation = json.enumValue("orientation", Orientation.class);
		List<Double> dividers = json.numbers("dividerPositions");
		Boolean pruneWhenEmpty = json.bool("pruneWhenEmpty");
		Boolean resizableWithParent = json.bool("resizableWithParent");
		Double sizePx = json.number("sizePx");
		Attributes attributes = readAttributes(json);
		List<ChildData> children = new ArrayList<>();
		for (JsonObj childJson : json.requiredObjects("children"))
			children.add(readChild(childJson));
		return build(json.path(), () -> new BranchData(id, orientation, dividers, children,
				pruneWhenEmpty, resizableWithParent, sizePx, attributes));
	}

	/**
	 * @param json
	 * 		Object representing a leaf.
	 *
	 * @return The leaf data.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the leaf is missing required fields, or has invalid values.
	 */
	private static LeafData readLeaf(JsonObj json) throws LayoutPersistenceException {
		String id = json.requiredString("id");
		Side side = json.enumValue("side", Side.class);
		Boolean collapsed = json.bool("collapsed");
		Double uncollapsedSize = json.number("uncollapsedSize");
		String selected = json.string("selected");
		Boolean canSplit = json.bool("canSplit");
		Boolean pruneWhenEmpty = json.bool("pruneWhenEmpty");
		Boolean resizableWithParent = json.bool("resizableWithParent");
		Double sizePx = json.number("sizePx");
		Attributes attributes = readAttributes(json);
		List<DockableData> dockables = new ArrayList<>();
		for (JsonObj dockableJson : json.requiredObjects("dockables"))
			dockables.add(readDockable(dockableJson));
		return build(json.path(), () -> new LeafData(id, side, collapsed, uncollapsedSize, selected, canSplit,
				dockables, pruneWhenEmpty, resizableWithParent, sizePx, attributes));
	}

	/**
	 * @param json
	 * 		Object representing a dockable.
	 *
	 * @return The dockable data.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the dockable is missing required fields, or has invalid values.
	 */
	private static DockableData readDockable(JsonObj json) throws LayoutPersistenceException {
		String id = json.requiredString("id");
		String title = json.string("title");
		Integer dragGroupMask = json.integer("dragGroupMask");
		Boolean closable = json.bool("closable");
		Boolean canBeDragged = json.bool("canBeDragged");
		Boolean canBeDroppedToNewWindow = json.bool("canBeDroppedToNewWindow");
		Attributes attributes = readAttributes(json);
		return build(json.path(), () -> new DockableData(id, title, dragGroupMask, closable, canBeDragged,
				canBeDroppedToNewWindow, attributes));
	}

	/**
	 * @param json
	 * 		Object with the {@code attributes} child element.
	 *
	 * @return The attributes, or an empty set when absent.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the attributes are not an object, or any value is not a primitive, list, or map.
	 */
	@SuppressWarnings("unchecked")
	private static Attributes readAttributes(JsonObj json) throws LayoutPersistenceException {
		JsonElement element = json.raw("attributes");
		if (element == null)
			return Attributes.empty();

		String path = json.path("attributes");
		if (!element.isJsonObject())
			throw new LayoutPersistenceException(path + ": expected an object");

		Object value = readValue(element, path);
		Map<String, Object> map = (Map<String, Object>) value;
		return Attributes.of(map);
	}

	/**
	 * Reads a value, which can be a primitive, list, or map. Recursively reads the value and its children.
	 *
	 * @param element
	 * 		Element to read.
	 * @param path
	 * 		Path to the element.
	 *
	 * @return The value, which is a primitive, list, or map.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the value is not a primitive, list, or map.
	 */
	private static Object readValue(JsonElement element, String path) throws LayoutPersistenceException {
		return switch (element) {
			case JsonObject object -> {
				Map<String, Object> map = new LinkedHashMap<>();
				for (Map.Entry<String, JsonElement> entry : object.entrySet())
					map.put(entry.getKey(), readValue(entry.getValue(), path + "." + entry.getKey()));
				yield map;
			}
			case JsonArray array -> {
				List<Object> list = new ArrayList<>(array.size());
				for (int i = 0; i < array.size(); i++)
					list.add(readValue(array.get(i), path + "[" + i + "]"));
				yield list;
			}
			case JsonPrimitive primitive -> {
				if (primitive.isString())
					yield primitive.getAsString();
				if (primitive.isBoolean())
					yield primitive.getAsBoolean();

				String text = primitive.getAsString();
				if (text.indexOf('.') < 0 && text.indexOf('e') < 0 && text.indexOf('E') < 0) {
					try {
						yield Long.parseLong(text);
					} catch (NumberFormatException ignored) {
						// Too big for a long, so it is kept as a double.
					}
				}
				yield primitive.getAsDouble();
			}
			case null, default -> throw new LayoutPersistenceException(path + ": null is not supported in attributes");
		};
	}

	/**
	 * Creates a model object, and puts the location in the complaint when the model refuses what the file says.
	 *
	 * @param path
	 * 		Path to the model object.
	 * @param builder
	 * 		Builder that creates the model object.
	 * @param <T>
	 * 		Type of model object.
	 *
	 * @return The model object.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the model cannot be built.
	 */
	private static <T> T build(String path, Builder<T> builder) throws LayoutPersistenceException {
		try {
			return builder.build();
		} catch (IllegalArgumentException e) {
			throw new LayoutPersistenceException(path + ": " + e.getMessage(), e);
		}
	}

	@FunctionalInterface
	private interface Builder<T> {
		T build() throws LayoutPersistenceException;
	}
}
