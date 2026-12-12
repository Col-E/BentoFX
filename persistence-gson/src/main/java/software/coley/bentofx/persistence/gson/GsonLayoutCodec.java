package software.coley.bentofx.persistence.gson;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import software.coley.bentofx.persistence.LayoutCodec;
import software.coley.bentofx.persistence.LayoutPersistenceException;
import software.coley.bentofx.persistence.model.LayoutSnapshot;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/**
 * A {@link LayoutCodec} that reads and writes JSON with Gson.
 *
 * @author Matt Coley
 */
public class GsonLayoutCodec implements LayoutCodec {
	// Disabling escaping for more legible JSON.
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
	private final boolean pretty;

	/**
	 * Creates a codec that writes pretty/indented JSON.
	 */
	public GsonLayoutCodec() {
		this(true);
	}

	/**
	 * @param pretty
	 * 		{@code true} to write pretty/indented JSON,
	 * 		{@code false} to write it on one line.
	 */
	public GsonLayoutCodec(boolean pretty) {
		this.pretty = pretty;
	}

	@Override
	public void write(LayoutSnapshot snapshot, OutputStream out) throws LayoutPersistenceException {
		JsonElement json = SnapshotWriter.write(snapshot);
		try {
			Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
			JsonWriter jsonWriter = new JsonWriter(writer);
			if (pretty)
				jsonWriter.setIndent("  ");
			GSON.toJson(json, jsonWriter);
			if (pretty)
				writer.write('\n');
			writer.flush();
		} catch (IOException | JsonParseException e) {
			throw new LayoutPersistenceException("Could not write the layout: " + e.getMessage(), e);
		}
	}

	@Override
	public LayoutSnapshot read(InputStream in) throws LayoutPersistenceException {
		JsonElement json;
		try {
			JsonReader reader = new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			reader.setStrictness(Strictness.STRICT);
			try {
				reader.peek();
			} catch (EOFException e) {
				throw new LayoutPersistenceException("The layout is empty", e);
			}
			json = GSON.fromJson(reader, JsonElement.class);

			if (reader.peek() != JsonToken.END_DOCUMENT)
				throw new LayoutPersistenceException("The layout has data after the end of the document");
		} catch (IOException | JsonParseException e) {
			throw new LayoutPersistenceException("The layout is not valid JSON: " + e.getMessage(), e);
		}
		return SnapshotReader.read(json);
	}
}
