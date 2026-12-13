package software.coley.bentofx.persistence.gson;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javafx.geometry.Orientation;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import software.coley.bentofx.persistence.LayoutPersistenceException;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.BranchData;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.FormatVersion;
import software.coley.bentofx.persistence.model.LayoutSnapshot;
import software.coley.bentofx.persistence.model.LeafData;
import software.coley.bentofx.persistence.model.RootData;
import software.coley.bentofx.persistence.model.WindowData;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link GsonLayoutCodec}.
 */
class GsonLayoutCodecTest {
	private final GsonLayoutCodec codec = new GsonLayoutCodec();

	@Test
	void decodingFileSampleMatchesGenerated() throws Exception {
		assertThat(read(sampleFile())).isEqualTo(sampleGenerated());
	}

	@Test
	void encodingGeneratedMatchesFileSample() throws Exception {
		assertThat(write(sampleGenerated())).isEqualTo(sampleFile());
	}

	@Test
	void compactOutputIsOneLineAndReadsBack() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		new GsonLayoutCodec(false).write(sampleGenerated(), out);

		String compact = out.toString(StandardCharsets.UTF_8);
		assertThat(compact).doesNotContain("\n").startsWith("{\"version\":{\"major\":1,\"minor\":0}");
		assertThat(read(compact)).isEqualTo(sampleGenerated());
	}

	@Test
	@SuppressWarnings("UnnecessaryUnicodeEscape")
	void textIsUtf8AndIsNotHtmlEscaped() throws Exception {
		String written = write(sampleGenerated());
		assertThat(written).contains("dark <&> \u00e9");
		assertThat(read(written).roots().getFirst().branch().attributes().get("app")).isEqualTo(sampleGenerated().roots().getFirst().branch().attributes().get("app"));
	}

	@Test
	void everyNullableFieldMayBeAbsent() throws Exception {
		LeafData leaf = new LeafData("l", null, null, null, null, null, List.of(), null, null, null, Attributes.empty());
		BranchData branch = new BranchData("b", null, null, List.of(leaf), null, null, null, Attributes.empty());
		LayoutSnapshot snapshot = new LayoutSnapshot(FormatVersion.CURRENT, List.of(new RootData(branch, null)));
		String json = write(snapshot);
		assertThat(json).doesNotContain("null").doesNotContain("attributes");
		assertThat(read(json)).isEqualTo(snapshot);
	}

	@Test
	void emptyLayoutRoundTrips() throws Exception {
		LayoutSnapshot snapshot = new LayoutSnapshot(FormatVersion.CURRENT, List.of());
		assertThat(read(write(snapshot))).isEqualTo(snapshot);
	}

	@Test
	void attributesKeepTheirTypesAcrossARoundTrip() throws Exception {
		Map<String, Object> values = new LinkedHashMap<>();
		values.put("long", 5L);
		values.put("whole double", 1.0);
		values.put("small", 1e-9);
		values.put("huge", 1e300);
		values.put("negative", -3);
		values.put("bool", false);
		values.put("string", "line\nbreak \"quoted\"");
		values.put("list", List.of(1, 2.5, "x", List.of(true), Map.of("k", 1)));
		values.put("empty list", List.of());
		values.put("empty map", Map.of());
		Attributes attributes = Attributes.of(values);
		DockableData dockable = new DockableData("d", null, null, null, null, null, attributes);
		LeafData leaf = new LeafData("l", null, null, null, null, null, List.of(dockable), null, null, null, attributes);
		BranchData branch = new BranchData("b", null, null, List.of(leaf), null, null, null, attributes);
		LayoutSnapshot snapshot = new LayoutSnapshot(FormatVersion.CURRENT, List.of(new RootData(branch, null)));

		LayoutSnapshot read = read(write(snapshot));

		assertThat(read).isEqualTo(snapshot);
		Attributes readAttributes = read.roots().getFirst().branch().attributes();
		assertThat(readAttributes.get("long")).isInstanceOf(Long.class);
		assertThat(readAttributes.get("whole double")).isInstanceOf(Double.class);
		assertThat(readAttributes.get("huge")).isEqualTo(1e300);
	}

	@Test
	void numbersAreWrittenWithTheirExactValue() throws Exception {
		WindowData window = new WindowData(0.1, -0.30000000000000004, 1e-3, 123456789.123456, false, null);
		LeafData a = new LeafData("a", null, null, 1.0 / 3, null, null, List.of(), null, null, 2.0 / 3, Attributes.empty());
		LeafData b = new LeafData("b", null, null, null, null, null, List.of(), null, null, null, Attributes.empty());
		BranchData branch = new BranchData("r", null, List.of(0.1 + 0.2), List.of(a, b), null, null, null, Attributes.empty());
		LayoutSnapshot snapshot = new LayoutSnapshot(FormatVersion.CURRENT, List.of(new RootData(branch, window)));
		assertThat(read(write(snapshot))).isEqualTo(snapshot);
	}

	@Test
	void unknownKeysAreIgnoredAtEveryLevel() throws Exception {
		JsonElement json = JsonParser.parseString(sampleFile());
		addUnknownKeys(json);

		// The version, roots, branches, leaves, dockables, windows and screen bounds are all given one.
		assertThat(json.toString()).contains("addedInAFutureMinorVersion");

		assertThat(read(json.toString())).isEqualTo(sampleGenerated());
	}

	@Test
	void aNewerMinorVersionIsReadable() throws Exception {
		String json = sampleFile().replace("\"minor\": 0", "\"minor\": 7");
		assertThat(read(json)).isEqualTo(new LayoutSnapshot(new FormatVersion(1, 7), sampleGenerated().roots()));
	}

	@Test
	void aDifferentMajorVersionIsRefusedBeforeAnythingElseIsRead() {
		// Nothing else in this file is valid for version 1, but the version is what is reported.
		assertFails("{\"version\": {\"major\": 2, \"minor\": 0}, \"roots\": \"not even a list\"}", "2.0", "major version 1");
		assertFails("{\"version\": {\"major\": 0, \"minor\": 9}, \"roots\": 5}", "0.9");
	}

	@Test
	void theVersionIsRequired() {
		assertFails("{\"roots\": []}", "$.version", "missing");
		assertFails("{\"version\": {\"major\": 1}, \"roots\": []}", "$.version.minor", "missing");
		assertFails("{\"version\": {\"major\": \"1\", \"minor\": 0}, \"roots\": []}", "$.version.major", "number");
		assertFails("{\"version\": {\"major\": -1, \"minor\": 0}, \"roots\": []}", "$.version", "negative");
	}

	@Test
	void rootsAreRequired() {
		assertFails("{\"version\": {\"major\": 1, \"minor\": 0}}", "$.roots", "missing");
		assertFails("{\"version\": {\"major\": 1, \"minor\": 0}, \"roots\": {}}", "$.roots", "array");
	}

	@Test
	@SuppressWarnings("DataFlowIssue")
	void problemsNameTheirLocation() throws Exception {
		JsonElement base = JsonParser.parseString(sampleFile());

		// roots[0].children[0].children[1].side
		assertThat(failure(base, "unknown side", o -> path(o, "roots", 0, "children", 0, "children", 1).addProperty("side", "MIDDLE")))
				.contains("$.roots[0].children[0].children[1].side", "MIDDLE", "LEFT");
		assertThat(failure(base, "bad type", o -> path(o, "roots", 0, "children", 0, "children", 0).addProperty("type", "tab")))
				.contains("$.roots[0].children[0].children[0].type", "tab");
		assertThat(failure(base, "no type", o -> path(o, "roots", 0, "children", 0, "children", 0).remove("type")))
				.contains("$.roots[0].children[0].children[0].type", "missing");
		assertThat(failure(base, "no id", o -> path(o, "roots", 1, "children", 0, "dockables", 0).remove("id")))
				.contains("$.roots[1].children[0].dockables[0].id", "missing");
		assertThat(failure(base, "wrong type", o -> path(o, "roots", 0, "children", 1).addProperty("collapsed", "yes")))
				.contains("$.roots[0].children[1].collapsed", "true or false");
		assertThat(failure(base, "mask", o -> path(o, "roots", 0, "children", 0, "children", 0, "dockables", 0).addProperty("dragGroupMask", 1.5)))
				.contains("roots[0].children[0].children[0].dockables[0].dragGroupMask", "whole number");
		assertThat(failure(base, "huge mask", o -> path(o, "roots", 0, "children", 0, "children", 0, "dockables", 0).addProperty("dragGroupMask", 5_000_000_000L)))
				.contains("dragGroupMask", "whole number");
		assertThat(failure(base, "no children", o -> path(o, "roots", 0).remove("children")))
				.contains("$.roots[0].children", "missing");
		assertThat(failure(base, "dockables not array", o -> path(o, "roots", 1, "children", 0).addProperty("dockables", "none")))
				.contains("$.roots[1].children[0].dockables", "array");
		assertThat(failure(base, "child not object", o -> path(o, "roots", 0).getAsJsonArray("children").set(0, new com.google.gson.JsonPrimitive(3))))
				.contains("$.roots[0].children[0]", "object");
		assertThat(failure(base, "divider not number", o -> path(o, "roots", 0).getAsJsonArray("dividerPositions").set(0, new com.google.gson.JsonPrimitive("half"))))
				.contains("$.roots[0].dividerPositions[0]", "number");
		assertThat(failure(base, "null attribute", o -> path(o, "roots", 0, "children", 0, "children", 0, "dockables", 1).getAsJsonObject("attributes").add("x", com.google.gson.JsonNull.INSTANCE)))
				.contains("attributes.x", "null");
		assertThat(failure(base, "window", o -> path(o, "roots", 0).getAsJsonObject("window").remove("maximized")))
				.contains("$.roots[0].window.maximized", "missing");
		assertThat(failure(base, "screen", o -> path(o, "roots", 1).getAsJsonObject("window").getAsJsonObject("screenBounds").remove("height")))
				.contains("$.roots[1].window.screenBounds.height", "missing");
	}

	@Test
	@SuppressWarnings("DataFlowIssue")
	void whatTheModelRefusesIsReportedWithItsLocation() throws Exception {
		JsonElement base = JsonParser.parseString(sampleFile());
		assertThat(failure(base, "selected", o -> path(o, "roots", 0, "children", 0, "children", 0).addProperty("selected", "ghost")))
				.contains("$.roots[0].children[0].children[0]", "ghost");
		assertThat(failure(base, "dividers", o -> path(o, "roots", 0).getAsJsonArray("dividerPositions").add(0.5)))
				.contains("$.roots[0]", "divider");
		assertThat(failure(base, "negative size", o -> path(o, "roots", 0, "children", 1).addProperty("sizePx", -4)))
				.contains("$.roots[0].children[1]", "sizePx");
		assertThat(failure(base, "blank id", o -> path(o, "roots", 0, "children", 1).addProperty("id", " ")))
				.contains("$.roots[0].children[1]", "blank");
		assertThat(failure(base, "duplicate id", o -> path(o, "roots", 1, "children", 0).addProperty("id", "tools")))
				.contains("$", "tools");
		assertThat(failure(base, "root with size", o -> path(o, "roots", 0).addProperty("sizePx", 10)))
				.contains("$.roots[0]", "sizePx");
		assertThat(failure(base, "screen without maximize", o -> path(o, "roots", 1).getAsJsonObject("window").addProperty("maximized", false)))
				.contains("$.roots[1].window", "maximized");
	}

	@Test
	void malformedJsonIsRefused() {
		assertFails("", "empty");
		assertFails("   \n ", "empty");
		assertFails("{\"version\": ", "not valid JSON");
		assertFails("not json", "not valid JSON");
		assertFails("[]", "$", "object");
		assertFails("5", "$", "object");
		assertFails("null", "$", "object");
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{\"version\": {\"major\": 1, \"minor\": 0}, \"roots\": [],}",          // trailing comma
			"{\"version\": {\"major\": 1, \"minor\": 0}, \"roots\": [,]}",          // empty element
			"{version: {\"major\": 1, \"minor\": 0}, \"roots\": []}",                // unquoted name
			"{'version': {\"major\": 1, \"minor\": 0}, \"roots\": []}",              // single quotes
			"{\"version\": {\"major\": 1, \"minor\": 0}, \"roots\": []} // comment", // comment
			"/* c */ {\"version\": {\"major\": 1, \"minor\": 0}, \"roots\": []}",   // comment
			"{\"version\": {\"major\": 1, \"minor\": 0}, \"roots\": []} {}",       // two documents
			"{\"version\": {\"major\": 1, \"minor\": 0}, \"roots\": []} garbage",  // trailing garbage
			"{\"version\": {\"major\": 1; \"minor\": 0}, \"roots\": []}",          // semicolon
	})
	void leniencyIsNotAccepted(String json) {
		assertThatThrownBy(() -> read(json)).isInstanceOf(LayoutPersistenceException.class);
	}

	@Test
	@SuppressWarnings("resource")
	void aFailingOutputStreamIsReported() {
		OutputStream broken = new OutputStream() {
			@Override
			public void write(int b) throws IOException {
				throw new IOException("disk full");
			}
		};
		assertThatThrownBy(() -> codec.write(sampleGenerated(), broken))
				.isInstanceOf(LayoutPersistenceException.class).hasMessageContaining("disk full").hasRootCauseInstanceOf(IOException.class);
	}

	@Test
	@SuppressWarnings("resource")
	void aFailingInputStreamIsReported() {
		InputStream broken = new InputStream() {
			@Override
			public int read() throws IOException {
				throw new IOException("device removed");
			}
		};
		assertThatThrownBy(() -> codec.read(broken))
				.isInstanceOf(LayoutPersistenceException.class).hasMessageContaining("device removed");
	}

	@Test
	void streamsAreFlushedButNotClosed() throws Exception {
		boolean[] closed = {false};
		ByteArrayOutputStream out = new ByteArrayOutputStream() {
			@Override
			public void close() throws IOException {
				closed[0] = true;
				super.close();
			}
		};
		codec.write(sampleGenerated(), out);
		assertThat(out.size()).isGreaterThan(0);
		assertThat(closed[0]).isFalse();

		boolean[] inClosed = {false};
		InputStream in = new ByteArrayInputStream(sampleFile().getBytes(StandardCharsets.UTF_8)) {
			@Override
			public void close() throws IOException {
				inClosed[0] = true;
				super.close();
			}
		};
		codec.read(in);
		assertThat(inClosed[0]).isFalse();
	}

	/**
	 * Asserts that a read fails with a {@link LayoutPersistenceException} and the message contains the given parts.
	 *
	 * @param json
	 * 		JSON to read.
	 * @param messageParts
	 * 		Parts of the message to expect.
	 */
	private void assertFails(String json, String... messageParts) {
		assertThatThrownBy(() -> read(json)).isInstanceOf(LayoutPersistenceException.class).hasMessageContainingAll(messageParts);
	}

	/**
	 * Generated sample layout.
	 *
	 * @return Sample layout generated by the model.
	 *
	 * @see #sampleFile() Same sample layout read from a file.
	 */
	@SuppressWarnings("UnnecessaryUnicodeEscape")
	private static LayoutSnapshot sampleGenerated() {
		DockableData project = new DockableData("project", "Project", 1, false, true, true, Attributes.empty());
		DockableData structure = new DockableData("structure", "Structure", 1, true, true, false, Attributes.builder().put("pinned", true).build());
		LeafData tools = new LeafData("tools", Side.LEFT, false, 250.0, "project", false, List.of(project, structure), false, false, 250.0, Attributes.empty());
		DockableData mainJava = new DockableData("Main.java", "Main.java", 0, true, true, true, Attributes.empty());
		LeafData editors = new LeafData("editors", Side.TOP, false, null, "Main.java", true, List.of(mainJava), true, true, null, Attributes.empty());
		BranchData workspace = new BranchData("workspace", Orientation.HORIZONTAL, List.of(0.25), List.of(tools, editors), true, true, null, Attributes.empty());
		DockableData logs = new DockableData("logs", "Logs", 1, false, true, true, Attributes.empty());
		LeafData bottom = new LeafData("bottom", Side.BOTTOM, true, 180.0, null, true, List.of(logs), false, false, 37.0, Attributes.empty());

		// Map.of has no order, which would make the file differ from run to run.
		Map<String, Object> ordered = new LinkedHashMap<>();
		ordered.put("theme", "dark <&> \u00e9");
		ordered.put("zoom", 1.5);
		ordered.put("whole", 2.0);
		ordered.put("recent", List.of(1, 2));
		Attributes app = Attributes.builder().put("app", ordered).build();
		BranchData main = new BranchData("main", Orientation.VERTICAL, List.of(0.8), List.of(workspace, bottom), false, null, null, app);
		WindowData mainWindow = new WindowData(100, 80, 1200, 800, false, null);

		DockableData log2 = new DockableData("log2", null, null, null, null, null, Attributes.empty());
		LeafData l2 = new LeafData("l2", null, null, null, null, null, List.of(log2), null, null, null, Attributes.empty());
		BranchData croot = new BranchData("croot:ABCDEFGH", null, null, List.of(l2), null, null, null, Attributes.empty());
		WindowData cWindow = new WindowData(2000, 100, 800, 600, true, new Rectangle2D(1920, 0, 1280, 1024));

		return new LayoutSnapshot(FormatVersion.CURRENT, List.of(new RootData(main, mainWindow), new RootData(croot, cWindow)));
	}

	/**
	 * @return Sample layout read from a file.
	 *
	 * @throws IOException
	 * 		When the file cannot be read.
	 * @see #sampleGenerated() Same sample layout generated by the model.
	 */
	private static String sampleFile() throws IOException {
		try (InputStream in = GsonLayoutCodecTest.class.getResourceAsStream("/layout-v1.json")) {
			assertThat(in).isNotNull();
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/**
	 * @param json
	 * 		JSON to read.
	 *
	 * @return Parsed layout snapshot.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the JSON is malformed.
	 */
	private LayoutSnapshot read(String json) throws LayoutPersistenceException {
		return codec.read(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
	}

	/**
	 * @param snapshot
	 * 		Snapshot to write.
	 *
	 * @return JSON of the snapshot.
	 *
	 * @throws LayoutPersistenceException
	 * 		When the snapshot cannot be written.
	 */
	private String write(LayoutSnapshot snapshot) throws LayoutPersistenceException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		codec.write(snapshot, out);
		return out.toString(StandardCharsets.UTF_8);
	}

	/**
	 * @param base
	 * 		JSON to start with.
	 * @param what
	 * 		Description of what is being tested.
	 * @param edit
	 * 		The edit to apply to the JSON before reading.
	 *
	 * @return The error message from reading the edited JSON.
	 */
	private String failure(JsonElement base, String what, Edit edit) {
		JsonObject copy = base.deepCopy().getAsJsonObject();
		edit.apply(copy);
		try {
			read(copy.toString());
		} catch (LayoutPersistenceException e) {
			return e.getMessage();
		}
		throw new AssertionError("Expected a failure for: " + what);
	}

	/**
	 * Utility for getting a JSON object via plain descriptions. For example:
	 * <ul>
	 *     <li>{@code path(root, "roots", 0, "children", 1)} gets the second child of the first root.</li>
	 *     <li>{@code path(root, "roots", 0, "children", 0, "children", 1)} gets the second child of the first child of the first root.</li>
	 *     <li>{@code path(root, "roots", 1, "window", "screenBounds")} gets the screen bounds of the second root's window.</li>
	 * </ul>
	 *
	 * @param root
	 * 		Root JSON object to traverse.
	 * @param steps
	 * 		Steps to traverse the JSON tree.
	 *
	 * @return The JSON object at the end of the path, or {@code null} if the path does not lead to an object.
	 */
	private static @Nullable JsonObject path(JsonObject root, Object... steps) {
		JsonElement current = root;
		for (Object step : steps)
			current = step instanceof Integer i ? current.getAsJsonArray().get(i) : current.getAsJsonObject().get((String) step);
		return current.isJsonObject() ? current.getAsJsonObject() : null;
	}

	/**
	 * Adds a key {@code addedInAFutureMinorVersion} that is otherwise unknown to the model at every level of the JSON tree.
	 *
	 * @param element
	 * 		Root element to traverse and add the key to.
	 */
	private static void addUnknownKeys(JsonElement element) {
		if (element instanceof JsonObject object) {
			object.entrySet().stream().filter(e -> !e.getKey().equals("attributes")).forEach(e -> addUnknownKeys(e.getValue()));
			object.add("addedInAFutureMinorVersion", JsonParser.parseString("{\"nested\": [1, {\"x\": null}]}"));
		} else if (element instanceof JsonArray array) {
			array.forEach(GsonLayoutCodecTest::addUnknownKeys);
		}
	}

	/**
	 * Consumer representing an edit to a JSON object.
	 */
	private interface Edit {
		/**
		 * @param root
		 * 		JSON object to edit.
		 */
		void apply(JsonObject root);
	}
}
