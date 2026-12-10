package software.coley.bentofx.persistence.core.api;

import software.coley.bentofx.Identifiable;
import software.coley.bentofx.control.DragDropStage;
import software.coley.bentofx.layout.container.DockContainerRootBranch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Represents the layout of a {@code Bento}, which is the root branches and
 * drag/drop stages it holds.
 *
 * <p>An instance holds JavaFX controls, so it should only be used on the
 * JavaFX Application Thread.</p>
 *
 * @author Phil Bryant
 */
public class BentoLayout implements Identifiable {

	private final String identifier;
	private final List<DockContainerRootBranch> rootBranches;
	private final List<DragDropStage> dragDropStages;
	private final Set<DragDropStage> showingDragDropStages;

	private BentoLayout(
			final String identifier,
			final List<DockContainerRootBranch> rootBranches,
			final List<DragDropStage> allDragDropStages,
			final Set<DragDropStage> showingDragDropStages
	) {
		this.identifier = Objects.requireNonNull(identifier);
		this.rootBranches = List.copyOf(rootBranches);
		this.dragDropStages = List.copyOf(allDragDropStages);

		// Identity, not equality. The question this set answers is "was *this*
		// stage showing", and DragDropStage is public and non-final, so a
		// subclass overriding equals would otherwise make two distinct stages
		// collapse into one entry. Set.copyOf would use equals.
		final Set<DragDropStage> showingCopy =
				Collections.newSetFromMap(new IdentityHashMap<>());
		showingCopy.addAll(showingDragDropStages);
		this.showingDragDropStages = Collections.unmodifiableSet(showingCopy);
	}

	/**
	 * {@return the identifier of the {@code Bento} this layout belongs to.}
	 */
	@Override
	public String getIdentifier() {
		return identifier;
	}

	/**
	 * {@return an immutable {@link List} of the
	 * {@link DockContainerRootBranch}es, in the order they were added.}
	 *
	 * <p>The branches are not attached to a {@code Scene}.</p>
	 */
	public List<DockContainerRootBranch> getRootBranches() {
		return rootBranches;
	}

	/**
	 * {@return an immutable {@link List} of the {@link DragDropStage}s, in the
	 * order they were added.}
	 *
	 * <p>The stages are not shown. {@link #wasShowing(DragDropStage)} reports
	 * whether each one was showing when its layout was saved.</p>
	 */
	public List<DragDropStage> getDragDropStages() {
		return dragDropStages;
	}

	/**
	 * {@return {@code true} when the {@link DragDropStage} was showing when its
	 * layout was saved, otherwise {@code false}.}
	 *
	 * @param dragDropStage the stage to ask about, compared by identity.
	 */
	public boolean wasShowing(final DragDropStage dragDropStage) {
		return showingDragDropStages.contains(dragDropStage);
	}

	/**
	 * Builds a {@link BentoLayout}.
	 */
	public static class BentoLayoutBuilder {

		private final String bentoId;
		private final List<DockContainerRootBranch> rootBranches =
				new ArrayList<>();
		private final List<DragDropStage> dragDropStages =
				new ArrayList<>();
		private final Set<DragDropStage> showingDragDropStages =
				Collections.newSetFromMap(new IdentityHashMap<>());

		/**
		 * Constructor.
		 * @param bentoId the identifier of the {@code Bento} this layout
		 * belongs to.
		 */
		public BentoLayoutBuilder(final String bentoId) {
			this.bentoId = Objects.requireNonNull(bentoId);
		}

		/**
		 * {@return this builder for chaining method calls.}
		 * @param rootBranch the {@link DockContainerRootBranch} to add.
		 */
		public BentoLayoutBuilder addRootBranch(
				final DockContainerRootBranch rootBranch
		) {
			rootBranches.add(Objects.requireNonNull(rootBranch));
			return this;
		}

		/**
		 * {@return this builder for chaining method calls.}
		 *
		 * @param dragDropStage the {@link DragDropStage} to add.
		 * @param wasShowing whether the stage was showing when its layout was
		 * saved.
		 */
		public BentoLayoutBuilder addDragDropStage(
				final DragDropStage dragDropStage,
				final boolean wasShowing
		) {
			dragDropStages.add(Objects.requireNonNull(dragDropStage));

			if (wasShowing) {
				showingDragDropStages.add(dragDropStage);
			}
			return this;
		}

		/**
		 * {@return the {@link BentoLayout} built from this builder.}
		 */
		public BentoLayout build() {
			return new BentoLayout(
					bentoId,
					rootBranches,
					dragDropStages,
					showingDragDropStages
			);
		}
	}
}
