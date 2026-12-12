package software.coley.bentofx.persistence.gson;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import javafx.geometry.Rectangle2D;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.ChildData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.model.RootData;
import software.coley.bentofx.persistence.model.WindowData;

import java.util.List;
import java.util.Map;

/**
 * Converts a {@link LayoutSnapshot} to a JSON tree.
 *
 * @author Matt Coley
 */
public final class SnapshotWriter {
	private SnapshotWriter() {}

	/**
	 * @param snapshot
	 * 		Snapshot of the layout.
	 *
	 * @return JSON tree of the snapshot.
	 */
	public static JsonElement write(LayoutSnapshot snapshot) {
		JsonObject version = new JsonObject();
		version.addProperty("major", snapshot.version().major());
		version.addProperty("minor", snapshot.version().minor());
		JsonArray roots = new JsonArray();
		snapshot.roots().forEach(root -> roots.add(writeRoot(root)));
		JsonObject top = new JsonObject();
		top.add("version", version);
		top.add("roots", roots);
		return top;
	}

	/**
	 * @param root
	 * 		Root data to write.
	 *
	 * @return JSON of the root.
	 */
	private static JsonObject writeRoot(RootData root) {
		JsonObject json = new JsonObject();
		writeBranch(json, root.branch(), root.window());
		return json;
	}

	/**
	 * @param window
	 * 		Window data to write.
	 *
	 * @return JSON of the window.
	 */
	private static JsonObject writeWindow(WindowData window) {
		JsonObject json = new JsonObject();
		json.addProperty("x", window.x());
		json.addProperty("y", window.y());
		json.addProperty("width", window.width());
		json.addProperty("height", window.height());
		json.addProperty("maximized", window.maximized());
		Rectangle2D screen = window.screenBounds();
		if (screen != null) {
			JsonObject screenJson = new JsonObject();
			screenJson.addProperty("x", screen.getMinX());
			screenJson.addProperty("y", screen.getMinY());
			screenJson.addProperty("width", screen.getWidth());
			screenJson.addProperty("height", screen.getHeight());
			json.add("screenBounds", screenJson);
		}
		return json;
	}

	/**
	 * @param child
	 * 		Child data to write.
	 *
	 * @return JSON of the child.
	 */
	private static JsonObject writeChild(ChildData child) {
		JsonObject json = new JsonObject();
		switch (child) {
			case BranchData branch -> {
				json.addProperty("type", "branch");
				writeBranch(json, branch, null);
			}
			case LeafData leaf -> {
				json.addProperty("type", "leaf");
				writeLeaf(json, leaf);
			}
		}
		return json;
	}

	/**
	 * @param json
	 * 		JSON object to write into.
	 * @param branch
	 * 		Branch data to write.
	 * @param window
	 * 		Window data to write, or {@code null} when there is none.
	 */
	private static void writeBranch(JsonObject json, BranchData branch, @Nullable WindowData window) {
		json.addProperty("id", branch.id());
		put(json, "orientation", branch.orientation() == null ? null : branch.orientation().name());
		put(json, "pruneWhenEmpty", branch.pruneWhenEmpty());
		put(json, "resizableWithParent", branch.resizableWithParent());
		put(json, "sizePx", branch.sizePx());
		List<Double> dividers = branch.dividerPositions();
		if (dividers != null) {
			JsonArray array = new JsonArray();
			dividers.forEach(array::add);
			json.add("dividerPositions", array);
		}
		if (window != null)
			json.add("window", writeWindow(window));
		writeAttributes(json, branch.attributes());
		JsonArray children = new JsonArray();
		branch.children().forEach(child -> children.add(writeChild(child)));
		json.add("children", children);
	}

	/**
	 * @param json
	 * 		JSON object to write into.
	 * @param leaf
	 * 		Leaf data to write.
	 */
	private static void writeLeaf(JsonObject json, LeafData leaf) {
		json.addProperty("id", leaf.id());
		put(json, "side", leaf.side() == null ? null : leaf.side().name());
		put(json, "collapsed", leaf.collapsed());
		put(json, "uncollapsedSize", leaf.uncollapsedSize());
		put(json, "selected", leaf.selected());
		put(json, "canSplit", leaf.canSplit());
		put(json, "pruneWhenEmpty", leaf.pruneWhenEmpty());
		put(json, "resizableWithParent", leaf.resizableWithParent());
		put(json, "sizePx", leaf.sizePx());
		writeAttributes(json, leaf.attributes());
		JsonArray dockables = new JsonArray();
		leaf.dockables().forEach(dockable -> dockables.add(writeDockable(dockable)));
		json.add("dockables", dockables);
	}

	/**
	 * @param dockable
	 * 		Dockable data to write.
	 *
	 * @return JSON of the dockable.
	 */
	private static JsonObject writeDockable(DockableData dockable) {
		JsonObject json = new JsonObject();
		json.addProperty("id", dockable.id());
		put(json, "title", dockable.title());
		put(json, "dragGroupMask", dockable.dragGroupMask());
		put(json, "closable", dockable.closable());
		put(json, "canBeDragged", dockable.canBeDragged());
		put(json, "canBeDroppedToNewWindow", dockable.canBeDroppedToNewWindow());
		writeAttributes(json, dockable.attributes());
		return json;
	}

	/**
	 * @param json
	 * 		JSON object to write into.
	 * @param attributes
	 * 		Attributes to write.
	 */
	private static void writeAttributes(JsonObject json, Attributes attributes) {
		if (!attributes.isEmpty())
			json.add("attributes", writeValue(attributes.asMap()));
	}

	/**
	 * @param value
	 * 		Value to write.
	 *
	 * @return JSON of the value.
	 */
	private static JsonElement writeValue(Object value) {
		return switch (value) {
			case String string -> new JsonPrimitive(string);
			case Boolean bool -> new JsonPrimitive(bool);
			case Long number -> new JsonPrimitive(number);
			case Double number -> new JsonPrimitive(number);
			case List<?> list -> {
				JsonArray array = new JsonArray();
				list.forEach(item -> array.add(writeValue(item)));
				yield array;
			}
			case Map<?, ?> map -> {
				JsonObject object = new JsonObject();
				map.forEach((key, item) -> object.add((String) key, writeValue(item)));
				yield object;
			}
			default -> throw new IllegalStateException("Attributes held an unsupported value: " + value.getClass());
		};
	}

	/**
	 * @param json
	 * 		JSON object to write into.
	 * @param key
	 * 		Entry key.
	 * @param value
	 * 		Value to write, or {@code null} to skip the entry.
	 */
	private static void put(JsonObject json, String key, @Nullable Object value) {
		switch (value) {
			case null -> {}
			case String string -> json.addProperty(key, string);
			case Boolean bool -> json.addProperty(key, bool);
			case Number number -> json.addProperty(key, number);
			default -> throw new IllegalStateException("Unsupported value for " + key + ": " + value.getClass());
		}
	}
}
