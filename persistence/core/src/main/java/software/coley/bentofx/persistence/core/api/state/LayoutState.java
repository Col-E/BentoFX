package software.coley.bentofx.persistence.core.api.state;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import static java.util.Objects.requireNonNull;

/**
 * Represents the state of a stored layout, which is its {@link BentoState}s
 * together with its display name and group.
 *
 * @param displayName the layout's human-readable name, or {@code null} when it
 * has none.
 * @param bentoStates the state that makes up the layout, possibly empty.
 * Copied.
 * @param group the group the layout belongs to, or {@code null} for none.
 * @param groups the group names when this is a group catalog, otherwise
 * empty. Copied.
 *
 * @author Phil Bryant
 */
public record LayoutState(
		@Nullable String displayName,
		List<BentoState> bentoStates,
		@Nullable String group,
		List<String> groups
) {

	/**
	 * Canonical constructor. Copies both lists, so the layout is immutable.
	 */
	public LayoutState {
		requireNonNull(bentoStates, "bentoStates");
		requireNonNull(groups, "groups");
		bentoStates = List.copyOf(bentoStates);
		groups = List.copyOf(groups);
	}

	/**
	 * Constructs an ungrouped layout that is not a group catalog.
	 *
	 * @param displayName the layout's human-readable name, or {@code null} when
	 * it has none.
	 * @param bentoStates the state that makes up the layout.
	 */
	public LayoutState(
			final @Nullable String displayName,
			final List<BentoState> bentoStates
	) {
		this(displayName, bentoStates, null, List.of());
	}

	/**
	 * {@return an ungrouped layout of the specified state with no display
	 * name.}
	 *
	 * @param bentoStates the state that makes up the layout.
	 */
	public static LayoutState of(final List<BentoState> bentoStates) {
		return new LayoutState(null, bentoStates);
	}

	/**
	 * {@return a group catalog holding the specified group names and no
	 * state.}
	 *
	 * @param groups the groups that exist.
	 */
	public static LayoutState ofGroups(final List<String> groups) {
		return new LayoutState(null, List.of(), null, groups);
	}

	/**
	 * {@return an entry recording which named layout is active, holding the
	 * active layout's identifier as its display name and no state.}
	 *
	 * @param layoutIdentifier the active layout's identifier, or {@code null}
	 * when no named layout is active.
	 */
	public static LayoutState ofActiveLayout(
			final @Nullable String layoutIdentifier
	) {
		return new LayoutState(layoutIdentifier, List.of());
	}

	/**
	 * {@return a copy of this layout with the specified display name and group,
	 * and the same state and groups.}
	 *
	 * @param displayName the name to store, or {@code null} to store none.
	 * @param group the group to store, or {@code null} for no group.
	 */
	public LayoutState withNaming(
			final @Nullable String displayName,
			final @Nullable String group
	) {
		return new LayoutState(displayName, bentoStates, group, groups);
	}

	/**
	 * {@return the layout's display name, if it has one.}
	 */
	public Optional<String> findDisplayName() {
		return Optional.ofNullable(displayName);
	}
}
