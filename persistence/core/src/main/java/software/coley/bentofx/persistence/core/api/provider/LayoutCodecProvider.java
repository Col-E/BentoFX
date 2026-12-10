package software.coley.bentofx.persistence.core.api.provider;

import software.coley.bentofx.persistence.core.api.codec.LayoutCodec;

/**
 * Supplies the {@link LayoutCodec} that decides the format a docking layout is
 * written in.
 *
 * @author Phil Bryant
 */
public interface LayoutCodecProvider extends Candidate {

	/**
	 * {@return a {@link LayoutCodec}.}
	 */
	LayoutCodec getLayoutCodec();
}
