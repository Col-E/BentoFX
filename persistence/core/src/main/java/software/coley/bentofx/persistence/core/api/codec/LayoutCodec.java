package software.coley.bentofx.persistence.core.api.codec;

import software.coley.bentofx.persistence.core.api.BentoStateException;
import software.coley.bentofx.persistence.core.api.state.LayoutState;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * Codec for encoding and decoding a {@link LayoutState} to and from some
 * persistence format (XML, JSON, and so on).
 *
 * @author Phil Bryant
 */
public interface LayoutCodec {

	/**
	 * Returns an identifier used to differentiate this {@link LayoutCodec}
	 * implementation from other {@link LayoutCodec} implementations.
	 * The identifier should be usable as a file extension. Forbidden characters
	 * include {@code <}, {@code >}, {@code :}, {@code "}, {@code /}, {@code \},
	 * {@code |}, {@code ?}, and {@code *}, control characters (ASCII 0–31), and
	 * {@code NUL}.
	 * @return an identifier used to differentiate this {@link LayoutCodec}.
	 */
	String getIdentifier();

	/**
	 * Encode the {@link LayoutState} and write it to the
	 * {@link OutputStream}.
	 *
	 * <p>The layout's {@link LayoutState#displayName()} is part of what
	 * is encoded, so a codec that drops {@link LayoutState#displayName()}
	 * will not be decoded to the same values from which it was encoded.</p>
	 *
	 * @param layout the {@link LayoutState} to be encoded.
	 * @param outputStream the {@link OutputStream} where the encoded
	 * {@link LayoutState} is to be written.
	 * @throws BentoStateException on error
	 */
	void encode(
			final LayoutState layout,
			final OutputStream outputStream
	) throws BentoStateException;

	/**
	 * Read the {@link LayoutState} from an {@link InputStream}.
	 *
	 * @param inputStream the stream a {@link LayoutState} was written to.
	 * @return the decoded {@link LayoutState}.
	 * @throws BentoStateException on error
	 */
	LayoutState decode(
			final InputStream inputStream
	) throws BentoStateException;
}
