import org.jspecify.annotations.NullMarked;

/**
 * Saving and restoring the layout of a BentoFX docking system.
 */
@NullMarked
module bento.fx.persistence {
    requires static org.jspecify;

    requires transitive bento.fx;
    requires javafx.controls;
    requires javafx.graphics;

    exports software.coley.bentofx.persistence;
    exports software.coley.bentofx.persistence.model;
}
