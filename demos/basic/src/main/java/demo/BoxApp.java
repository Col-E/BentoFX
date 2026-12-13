package demo;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.geometry.Side;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.InnerShadow;
import javafx.scene.layout.BorderPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.jspecify.annotations.Nullable;
import software.coley.bentofx.Bento;
import software.coley.bentofx.building.DockBuilding;
import software.coley.bentofx.dockable.Dockable;
import software.coley.bentofx.event.DockEvent;
import software.coley.bentofx.layout.container.DockContainerBranch;
import software.coley.bentofx.layout.container.DockContainerLeaf;
import software.coley.bentofx.path.DockContainerPath;
import software.coley.bentofx.persistence.LayoutPersistence;
import software.coley.bentofx.persistence.LayoutPersistenceException;
import software.coley.bentofx.persistence.LoadResult;
import software.coley.bentofx.persistence.PersistenceHooks;
import software.coley.bentofx.persistence.gson.GsonLayoutCodec;
import software.coley.bentofx.persistence.model.Attributes;
import software.coley.bentofx.persistence.model.DockableData;
import software.coley.bentofx.persistence.model.LayoutSnapshot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BoxApp extends Application {
	private static final Pattern EDITOR_ID = Pattern.compile("class-(\\d+)");
	private static final String TEXT = "text";
	private Bento bento;
	private Stage stage;
	private LayoutPersistence persistence;
	private LayoutSnapshot defaultLayout;
	private Path layoutFile;
	private boolean restoring;

	@Override
	public void start(Stage stage) {
		this.stage = stage;
		stage.setWidth(1000);
		stage.setHeight(700);

		bento = new Bento();
		bento.placeholderBuilding().setDockablePlaceholderFactory(dockable -> new Label("Empty Dockable"));
		bento.placeholderBuilding().setContainerPlaceholderFactory(container -> new Label("Empty Container"));
		bento.events().addEventListener((DockEvent event) -> {
			switch (event) {
				case DockEvent.LayoutRestoring layoutRestoring -> restoring = true;
				case DockEvent.LayoutRestored layoutRestored -> restoring = false;
				case DockEvent.DockableClosing closingEvent when !restoring -> handleDockableClosing(closingEvent);
				default -> {}
			}
		});

		// Add dummy menus to every leaf, including those the user creates by splitting a leaf.
		DockBuilding builder = bento.dockBuilding();
		builder.setLeafInitializer(leaf -> leaf.setMenuFactory(d -> addSideOptions(new ContextMenu(), d)));

		// Put the scene together, menu-bar up top, workspace in the middle, tools on the bottom.
		DockContainerBranch branchRoot = buildDefaultLayout(builder);
		BorderPane content = new BorderPane(branchRoot);
		content.setTop(buildMenuBar());
		Scene scene = new Scene(content);
		scene.getStylesheets().add("/bento.css");
		stage.setScene(scene);

		// Set up persistence to save and load the layout.
		// The hooks are where the application saves what is in the dockables, and makes them when they are not there.
		persistence = new LayoutPersistence(bento, new GsonLayoutCodec(), stage::getScene);
		persistence.setHooks(new DemoPersistHooks());
		startPersistence();

		// Save the layout when the user closes the window. The windows dragged out of it are still there to be saved
		// at this point, but not once it is hidden. Doing this in Application.stop() would miss them.
		stage.setOnCloseRequest(e -> shutdownPersistence());
		stage.setOnHidden(e -> System.exit(0));
		stage.show();
	}

	/**
	 * Saves the default layout so it can be restored, and then loads the saved layout if there is one. Starts autosave.
	 */
	private void startPersistence() {
		try {
			// This is done first, so it is the layout as the application builds it.
			defaultLayout = persistence.capture();

			// Find the existing layout file, or make one to start saving to.
			Path directory = Path.of(System.getProperty("user.home"), ".bentofx-demo");
			Files.createDirectories(directory); // Saving does not make directories.
			layoutFile = directory.resolve("layout.json");
		} catch (LayoutPersistenceException | IOException e) {
			showError("Layouts will not be saved", e);
			return;
		}

		// Load the saved layout if there is one.
		// If it fails, keep the file as .bad and restore the default layout.
		if (Files.exists(layoutFile)) {
			try {
				report(persistence.load(layoutFile));
			} catch (LayoutPersistenceException e) {
				showError("The saved layout could not be loaded. Reverting to default, keeping bad layout for diagnosis", e);
				keepBadFile();
			}
		}

		try {
			// A first run, or a layout that could not be loaded, has no file yet. The default layout is the first one.
			if (persistence.lastPath() == null)
				persistence.save(layoutFile);
			persistence.autosave(Duration.seconds(5), e -> showError("The layout could not be autosaved", e));
		} catch (LayoutPersistenceException e) {
			showError("Layouts will not be saved", e);
		}
	}

	/**
	 * Moves the layout file to a .bad file, and restores the default layout.
	 */
	private void keepBadFile() {
		// Move the layout file to a .bad file, so it can be examined.
		try {
			Files.move(layoutFile, layoutFile.resolveSibling("layout.json.bad"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			System.err.println("Could not move " + layoutFile + ": " + e);
		}

		// Roll back to the known-good default layout.
		try {
			persistence.restore(defaultLayout);
		} catch (LayoutPersistenceException e) {
			System.err.println("Could not restore the default layout: " + e);
		}
	}

	/**
	 * Saves the layout one last time.
	 */
	private void shutdownPersistence() {
		try {
			persistence.shutdown();
		} catch (LayoutPersistenceException e) {
			System.err.println("The layout could not be saved: " + e);
		}
	}

	/**
	 * @param builder
	 * 		Builder for dockables and containers.
	 *
	 * @return Root branch of the default layout.
	 */
	private DockContainerBranch buildDefaultLayout(DockBuilding builder) {
		DockContainerBranch branchRoot = builder.root("root");
		DockContainerBranch branchWorkspace = builder.branch("workspace");
		DockContainerLeaf leafWorkspaceTools = builder.leaf("workspace-tools");
		DockContainerLeaf leafWorkspaceHeaders = builder.leaf("workspace-headers");
		DockContainerLeaf leafTools = builder.leaf("misc-tools");

		branchWorkspace.setPruneWhenEmpty(false);
		leafWorkspaceTools.setPruneWhenEmpty(false);
		leafTools.setPruneWhenEmpty(false);
		leafTools.setPruneWhenEmpty(false);

		// These leaves shouldn't auto-expand. They are intended to be a set size.
		DockContainerBranch.setResizableWithParent(leafTools, false);
		DockContainerBranch.setResizableWithParent(leafWorkspaceTools, false);

		// Root: Workspace on top, tools on bottom
		// Workspace: Explorer on left, primary editor tabs on right
		branchRoot.setOrientation(Orientation.VERTICAL);
		branchWorkspace.setOrientation(Orientation.HORIZONTAL);
		branchRoot.addContainers(branchWorkspace, leafTools);
		branchWorkspace.addContainers(leafWorkspaceTools, leafWorkspaceHeaders);

		// Changing tool header sides to be aligned with application's far edges (to facilitate better collapsing UX)
		leafWorkspaceTools.setSide(Side.LEFT);
		leafTools.setSide(Side.BOTTOM);

		// Tools shouldn't allow splitting (mirroring intellij behavior)
		leafWorkspaceTools.setCanSplit(false);
		leafTools.setCanSplit(false);

		// Primary editor space should not prune when empty
		leafWorkspaceHeaders.setPruneWhenEmpty(false);

		// Set intended sizes for tools (leaf does not need to be a direct child, just some level down in the chain)
		branchRoot.setContainerSizePx(leafTools, 200);
		branchRoot.setContainerSizePx(leafWorkspaceTools, 300);

		// Make the bottom collapsed by default
		branchRoot.setContainerCollapsed(leafTools, true);

		// Adding dockables to the leafs
		leafWorkspaceTools.addDockables(
				buildTool(builder, "workspace", 1, 0, "Workspace"),
				buildTool(builder, "bookmarks", 1, 1, "Bookmarks"),
				buildTool(builder, "modifications", 1, 2, "Modifications")
		);
		leafTools.addDockables(
				buildTool(builder, "logging", 2, 0, "Logging"),
				buildTool(builder, "terminal", 2, 1, "Terminal"),
				buildTool(builder, "problems", 2, 2, "Problems")
		);
		for (int i = 1; i <= 5; i++)
			leafWorkspaceHeaders.addDockable(buildEditor(builder, i, null));
		return branchRoot;
	}

	/**
	 * @return Menu bar with a file menu and a layout menu.
	 */
	private MenuBar buildMenuBar() {
		MenuItem save = new MenuItem("Save");
		save.setOnAction(e -> {
			try {
				persistence.save(layoutFile);
			} catch (LayoutPersistenceException ex) {
				showError("The layout could not be saved", ex);
			}
		});
		MenuItem load = new MenuItem("Load");
		load.setOnAction(e -> {
			try {
				report(persistence.load(layoutFile));
			} catch (LayoutPersistenceException ex) {
				showError("The layout could not be loaded", ex);
			}
		});
		MenuItem reset = new MenuItem("Reset");
		reset.setOnAction(e -> {
			try {
				persistence.restore(defaultLayout);
			} catch (LayoutPersistenceException ex) {
				showError("The layout could not be reset", ex);
			}
		});
		MenuItem newEditor = new MenuItem("New Editor");
		newEditor.setOnAction(e -> openEditor());
		Menu layout = new Menu("Layout", null, newEditor, new SeparatorMenuItem(), save, load, reset);
		MenuItem exit = new MenuItem("Exit");
		exit.setOnAction(e -> {
			shutdownPersistence();
			Platform.exit();
		});
		return new MenuBar(new Menu("File", null, exit), layout);
	}

	/**
	 * Opens a new editor in the workspace.
	 */
	private void openEditor() {
		int number = 1;
		while (bento.search().dockable("class-" + number) != null)
			number++;

		DockContainerPath path = bento.search().container("workspace-headers");
		if (path == null || !(path.tailContainer() instanceof DockContainerLeaf leaf))
			return;

		Dockable editor = buildEditor(bento.dockBuilding(), number, null);
		leaf.addDockable(editor);
		leaf.selectDockable(editor);
	}

	/**
	 * New dockable for a tool tab.
	 *
	 * @param builder
	 * 		Dockable builder.
	 * @param id
	 * 		Tool identifier.
	 * @param s
	 * 		Tool icon shape mode, 0=Circle, 1=Triangle, 2=Square.
	 * @param i
	 * 		Unique incrementing number identifier for the tool, used to make the icon color.
	 * @param title
	 * 		Tool title.
	 *
	 * @return
	 */
	private Dockable buildTool(DockBuilding builder, String id, int s, int i, String title) {
		Dockable dockable = buildDockable(builder, "tool-" + id, s, i, title);
		dockable.setNode(new Label("<" + title + ":" + i + ">"));
		return dockable;
	}

	/**
	 * New dockable for an editor tab.
	 *
	 * @param builder
	 * 		Dockable builder.
	 * @param number
	 * 		Unique incrementing number identifier for the editor.
	 * @param text
	 * 		Editor text, or {@code null} for a default placeholder.
	 */
	private Dockable buildEditor(DockBuilding builder, int number, @Nullable String text) {
		Dockable dockable = buildDockable(builder, "class-" + number, 0, (number - 1) % 5, "Class " + number);
		dockable.setNode(new TextArea(text == null ? "<Class " + number + ":" + (number - 1) + ">" : text));
		return dockable;
	}

	/**
	 * New dockable with a title and icon.
	 *
	 * @param builder
	 * 		Dockable builder.
	 * @param id
	 * 		Unique identifier for the dockable.
	 * @param s
	 * 		Tool icon shape mode, 0=Circle, 1=Triangle, 2=Square.
	 * @param i
	 * 		Unique incrementing number identifier for the dockable, used to make the icon color.
	 * @param title
	 * 		Dockable title.
	 *
	 * @return New dockable with a title and icon.
	 */
	private Dockable buildDockable(DockBuilding builder, String id, int s, int i, String title) {
		Dockable dockable = builder.dockable(id);
		dockable.setTitle(title);
		dockable.setIconFactory(d -> makeIcon(s, i));
		dockable.setContextMenuFactory(d -> new ContextMenu(
				new MenuItem("Menu for : " + dockable.getTitle()),
				new SeparatorMenuItem(),
				new MenuItem("Stuff")
		));
		if (s > 0) {
			dockable.setDragGroupMask(1);
			dockable.setClosable(false);
		}
		return dockable;
	}

	private void handleDockableClosing(DockEvent.DockableClosing closingEvent) {
		final Dockable dockable = closingEvent.dockable();
		if (!dockable.getTitle().startsWith("Class "))
			return;

		final Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
		alert.setTitle("Confirmation");
		alert.setHeaderText(null);
		alert.setContentText("Save changes to [" + dockable.getTitle() + "] before closing?");
		alert.getButtonTypes().setAll(
				ButtonType.YES,
				ButtonType.NO,
				ButtonType.CANCEL
		);

		final ButtonType result = alert.showAndWait()
				.orElse(ButtonType.CANCEL);

		if (result.equals(ButtonType.YES)) {
			// simulate saving
			System.out.println("Saving " + dockable.getTitle() + "...");
		} else if (result.equals(ButtonType.NO)) {
			// nothing to do - just close
		} else if (result.equals(ButtonType.CANCEL)) {
			// prevent closing
			closingEvent.cancel();
		}
	}

	private void report(LoadResult result) {
		List<String> problems = new ArrayList<>(result.warnings());
		result.bare().forEach(id -> problems.add("'" + id + "' could not be made, and has a placeholder"));
		if (!problems.isEmpty())
			showLater(Alert.AlertType.WARNING, "The layout was loaded, but:\n" + String.join("\n", problems));
	}

	private void showError(String message, Exception e) {
		showLater(Alert.AlertType.ERROR, message + ":\n" + e.getMessage());
	}

	private static void showLater(Alert.AlertType type, String message) {
		System.err.println(message);
		Platform.runLater(() -> new Alert(type, message).show());
	}

	private static Shape makeIcon(int shapeMode, int i) {
		final int radius = 6;
		Shape icon = switch (shapeMode) {
			case 1 -> new Polygon(radius, 0, 0, radius * 2, radius * 2, radius * 2);
			case 2 -> new Rectangle(radius * 2, radius * 2);
			default -> new Circle(radius);
		};
		switch (i) {
			case 0 -> icon.setFill(Color.RED);
			case 1 -> icon.setFill(Color.ORANGE);
			case 2 -> icon.setFill(Color.LIME);
			case 3 -> icon.setFill(Color.CYAN);
			case 4 -> icon.setFill(Color.BLUE);
			case 5 -> icon.setFill(Color.PURPLE);
			default -> icon.setFill(Color.GREY);
		}
		icon.setEffect(new InnerShadow(BlurType.ONE_PASS_BOX, Color.BLACK, 2F, 10F, 0, 0));
		return icon;
	}

	private static ContextMenu addSideOptions(ContextMenu menu, DockContainerLeaf space) {
		for (Side side : Side.values()) {
			MenuItem item = new MenuItem(side.name());
			item.setGraphic(new Label(side == space.getSide() ? "✓" : " "));
			item.setOnAction(e -> space.setSide(side));
			menu.getItems().add(item);
		}
		return menu;
	}

	/**
	 * Persistence hooks for the demo application.
	 */
	private class DemoPersistHooks implements PersistenceHooks {
		@Override
		public void saveDockable(Dockable dockable, Attributes.Builder out) {
			if (dockable.getNode() instanceof TextArea editor)
				out.put(TEXT, editor.getText());
		}

		@Override
		public @Nullable Dockable resolveDockable(String id, DockableData data) {
			// An editor that was open when the layout was last saved should be made again, with its text restored.
			// Anything else is something we don't know how to make, so it is left as a placeholder.
			Matcher matcher = EDITOR_ID.matcher(id);
			if (!matcher.matches())
				return null;
			return buildEditor(bento.dockBuilding(), Integer.parseInt(matcher.group(1)), data.attributes().getString(TEXT, ""));
		}

		@Override
		public DockableData beforeApply(Dockable dockable, DockableData data) {
			// Restore the text of a previously opened editor dockable tab.
			if (dockable.getNode() instanceof TextArea editor && data.attributes().containsKey(TEXT))
				editor.setText(data.attributes().getString(TEXT, ""));
			return data;
		}
	}
}
