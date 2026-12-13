# Persistence

Bento offers persistence _(saving/loading pre-defined layouts)_ as an optional module.
You can use the GSON reference implementation, or implement your own `LayoutCodec` to read/write the layout in a format of your choosing.

| Module             | Contents                                                                           |
|--------------------|------------------------------------------------------------------------------------|
| `persistence`      | The layout API + models, `LayoutPersistence`, `PersistenceHooks` and `LoadResult`. |
| `persistence-gson` | `GsonLayoutCodec`, which reads and writes the model as JSON.                       |

```groovy
implementation "software.coley.bento-fx:persistence-gson:${version}"
```

```java
LayoutCodec codec = new GsonLayoutCodec();
LayoutPersistence persistence = new LayoutPersistence(bento, codec, () -> stage.getScene());

persistence.load(path);                                   
persistence.autosave(Duration.seconds(5), e -> log(e));

stage.setOnCloseRequest(e -> persistence.shutdown());
```

## Identifiers

When restoring from a saved layout, Bento needs to know which live containers and dockables match the ones in the file.
In your application code, be sure to have a consistent scheme for naming `DockContainer` and `Dockable` instances.
Duplicates are not allowed and will cause problems if they occur in the same layout.

## Loading a layout

Whatever is in the file is treated as authoritative. The live layout is changed to match it.
If the file says a container or dockable is there, it will update the live instance to match its details, or create
a new one if it does not exist yet. For containers and dockables that are live but do not exist in the file, those
get removed from the live layout.

> Does this effect the events fired?

Yes and no.

You can observe the process of loading a layout via `DockEvent.LayoutRestoring` and `DockEvent.LayoutRestored`.
The former is fired before any changes are made, and the latter is fired after all changes are made.

All of the normal events for adding/removing containers and dockables are fired during the load process,
so if you have listeners for `DockableAdded`, `DockableRemoved`, etc. those will fire during restoration.
If you have some logic that, for instance, cancels the closing of a dockable after showing a prompt, 
you should skip that logic between `LayoutRestoring` and `LayoutRestored`.

If the restoration of a layout fails, `LayoutRestored` is still fired, but the layout may be partially restored.
The `LoadResult` returned by `load` will contain any problems that occurred during the load.

Further below in [Hooks](#hooks) are the details of how to make new items and update existing ones.

### Saving a layout

> What gets saved?

The following are persisted in the layout file:

| Item      | Saved                                                                                |
|-----------|--------------------------------------------------------------------------------------|
| Root      | Window position, size, and maximized state with its screen                           |
| Branch    | Orientation, divider positions, `pruneWhenEmpty`                                     |
| Leaf      | Side, collapsed state and size, selected dockable, `canSplit`, `pruneWhenEmpty`      |
| Container | `resizableWithParent`, and its size in pixels when it is not resized with its parent |
| Dockable  | Title, drag group, `closable`, `canBeDragged`, `canBeDroppedToNewWindow`             |

> Looks like some things are missing. What about icons, tooltips, menus, content and placeholders?

These cannot be easily represented in a way that would work nicely between different applications, so that's left to
your application logic to handle. The way you can do this is via the `PersistenceHooks` interface, which has methods
for saving and restoring containers and dockables.

> So, how do I save a layout?

Assuming you have set up a `LayoutPersistence` instance like the example above, you can call `persistence.save(path)` to save the layout to a file.
If you want to automatically save the layout every so often, you can call `persistence.autosave(interval, errorHandler)` to have it check for changes and write the file if needed.

You should also call `persistence.shutdown()` when your application is exiting, so that any pending writes are completed and the autosave is stopped.

### Hooks

`PersistenceHooks` has default methods, so override what you need, and give pass it to `persistence.setHooks(...)`.

| Hook                                                         | Use                                                                                                                                                                                                                        |
|--------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `saveContainer`, `saveDockable`                              | Add values to the `Attributes` that are saved with an item. They can be strings, numbers, booleans, and lists and maps of those.                                                                                           |
| `resolveDockable(id, data)`                                  | Make a dockable that is in the persisted layout and not live, with its content. `data.attributes()` has what `saveDockable` added.                                                                                         |
| `beforeApply(...)` for roots, branches, leaves and dockables | Called just before saved state is applied to a live item. Return changed data, or `null` (a root: `data.withWindow(null)`) to apply none of it. Also where to put saved attributes back into an item that is live already. |

If you refer to the [demo application](../demos/basic/src/main/java/demo/BoxApp.java) which models a small IDE, you can see how its implementation
of the hooks in `DemoPersistHooks` saves and restores text content in each editor tab. Saving puts the text into the `Attributes` of the `Dockable`,
and restoring reads it back out and sets it into the `TextArea` that is the content of the dockable.