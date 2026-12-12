import org.jspecify.annotations.NullMarked;

/**
 * Gson (JSON) file format for saving and restoring BentoFX layouts.
 */
@NullMarked
module bento.fx.persistence.gson {
    requires static org.jspecify;

    requires transitive bento.fx.persistence;
    requires javafx.graphics;
    requires com.google.gson;

    exports software.coley.bentofx.persistence.gson;
}
