# Docking and Persistence Requirements

The goal is to replace a Swing docking framework (JIDE Docking) with a JavaFX docking framework that can save and restore layouts. The requirements below come from how the existing Swing applications use docking, and from needs implied by how the applications are deployed. The JIDE and BentoFX columns show how far each framework meets a requirement.

## Legend

● The framework meets the requirement.

◐ The framework does not provide the required functionality, but its public API lets an application build it.

○ The framework does not meet the requirement, and its public API does not let an application build it.

n/a The requirement does not apply.

The BentoFX column covers BentoFX core together with the persistence modules in pull request #59. Notes follow each table.

## Docking

These requirements apply to the docking framework itself, whether or not layouts are persisted.

| # | Requirement | JIDE | BentoFX |
|---|---|:---:|:---:|
| D‑1 | **Dockable content.** A dockable displays application content with a title, a tab title, an icon, a tooltip and a context menu. | ● | ◐ |
| D‑2 | **Arrangement.** Dockables can be grouped in tabs, arranged in horizontal and vertical splits, docked to the sides of a window, and collapsed and expanded. | ● | ● |
| D‑3 | **Floating windows.** A dockable or a group of dockables can be moved into its own window. A floating window can be maximized and restored. | ● | ● |
| D‑4 | **Floating windows stay reachable.** A floating window is kept within the usable bounds of the current screens, even after the monitor arrangement has changed. | ◐ | ● |
| D‑5 | **Rearranging by drag and drop.** Users rearrange dockables by dragging them. The application can limit where a dockable may be dropped and whether it can be closed. | ● | ● |
| D‑6 | **Float with one action.** A dockable's header offers an action that moves the dockable into its own floating window, without dragging it. | ● | ◐ |
| D‑7 | **Return to the previous position.** A floating dockable offers an action that returns it to the docking area and position it was floated from. | ● | ◐ |
| D‑8 | **Programmatic control.** The application can add, remove, show, hide, activate and close a dockable, and can find which dockables are showing and which one is active. | ● | ● |
| D‑9 | **Default placement.** A dockable shown for the first time appears in a placement the application defines. | ● | ● |
| D‑10 | **Attention.** The application can draw the user's attention to a dockable, including one that is already active. | ◐ | ◐ |
| D‑11 | **Header actions.** The application can add its own actions to a dockable's header. | ● | ◐ |
| D‑12 | **Events.** The application is notified when a dockable is shown, hidden, activated or closed. | ● | ● |
| D‑13 | **Lazy content.** The content of a dockable can be created after the docking area is built, when it is first needed. | ◐ | ● |
| D‑14 | **Permissions.** Whether a dockable is shown can depend on what the current user is allowed to see. | ● | ● |
| D‑15 | **Nested docking areas.** A dockable can contain a docking area of its own, independent of the one it sits in. | ● | ● |
| D‑16 | **Several docking areas.** One application can have several independent docking areas, and several applications can each have their own. | ● | ● |
| D‑17 | **Undo and redo.** Layout changes can be undone and redone, up to a limit. | ● | ◐ |

Notes:

- D-1. BentoFX has one title, used for the header. There is no separate tab title.
- D-4. JIDE can float a window off screen after the monitor arrangement changes, which the applications correct themselves. BentoFX places a stage created by dragging on a visible screen, and moves a restored stage onto one.
- D-6. BentoFX can create a floating window for a dockable through its public API, so an application can add the action to a header or context menu.
- D-7. BentoFX does not remember where a floating dockable came from. An application can record its previous position when it moves, and return it there.
- D-10. JIDE notifies an active frame only through a `DockableFrame` subclass, which the applications provide. BentoFX has no built-in attention effect, but its public API lets one be built, for example with a custom header factory whose headers can flash, or by changing a dockable's icon or title.
- D-11. BentoFX header actions require a custom header factory.
- D-13. JIDE expects every frame to exist before a layout loads. The applications work around the empty frames it otherwise shows.
- D-15. In BentoFX, a dockable's content can hold a root branch of another `Bento`. Placing it there after a restore is up to the application.
- D-17. BentoFX has no built-in undo and redo, but its public API lets one be built. Layout changes can be observed and reapplied, and captured layout states can be compared to detect a change.

## Persistence

### What a layout records

| # | Requirement | JIDE | BentoFX |
|---|---|:---:|:---:|
| P‑1 | **The whole arrangement.** A saved layout restores the containers and their nesting, split orientations and divider positions, tab order and the selected tab, header sides, collapsed state and sizes, and each floating window's position, size, state and visibility. | ● | ● |
| P‑2 | **Restored windows stay reachable.** A floating window restored from a layout is placed within the usable bounds of the current screens, even when the layout was saved with a different monitor arrangement. | ◐ | ● |
| P‑3 | **Identifiers, not content.** A layout records each dockable by a stable identifier only. The application supplies a dockable's content and properties when the layout is restored, so content can be created lazily, can change between application versions, and can depend on the user's permissions. | ◐ | ● |
| P‑4 | **Missing dockables are skipped.** A dockable the application does not or cannot supply is left out of the restored layout. The rest of the layout still restores. | ◐ | ● |
| P‑5 | **Runtime changes.** After a dockable is restored, the application can still change its properties while the application runs. | ● | ● |
| P‑6 | **Application data with a layout.** The application can keep its own settings, such as the main window's bounds, alongside each stored layout, keyed by the layout's identifier. | ● | ◐ |

Notes:

- P-3 and P-4. JIDE restores every frame in a saved layout, including frames that do not exist yet or that the user may not see. The applications hide those frames afterwards.
- P-6. JIDE can save application settings in the same file as the docking layout.
- P-6. BentoFX saves only the docking layout. An application can save its settings separately under the same layout identifier.

### Session, default and named layouts

| # | Requirement | JIDE | BentoFX |
|---|---|:---:|:---:|
| P‑7 | **Session layout.** The layout on screen is restored when the application starts, and saved when it exits. | ● | ● |
| P‑8 | **Periodic saving.** While the application runs, the layout is saved periodically when it has changed, so changes are not lost if the application ends without saving. | ◐ | ● |
| P‑9 | **No accidental overwrites.** A save never replaces a stored layout with an empty capture. A restore that times out does not cause the stored layout to be replaced by a default. | ◐ | ● |
| P‑10 | **Default layout.** The application defines a default layout, which is used when nothing is stored and which the user can return to on demand. It is not listed among the user's named layouts. | ● | ● |
| P‑11 | **Named layouts.** Users can save the current layout under a name, with a warning before overwriting an existing one, and can list, restore, rename and delete their named layouts. | ◐ | ● |
| P‑12 | **Names and identifiers.** A layout's display name is separate from the identifier it is stored under. An identifier can be derived from a display name. | ◐ | ● |
| P‑13 | **Portable identifiers.** Identifier rules are the same on Windows, macOS and Linux, so a layout that can be stored on one platform can be stored on all of them. | ◐ | ● |
| P‑14 | **Reserved identifiers.** The identifiers the framework uses for its own entries, such as the session layout, cannot be taken by a layout a user names. | ◐ | ● |
| P‑15 | **Active layout.** The framework remembers which named layout is active, so the right one is shown as selected after a restart. | ◐ | ● |
| P‑16 | **Layout management API.** The operations above are available through the API, so an application can build its own interface for them. A ready-made menu, with all user-visible text replaceable for localization, shows them in use. | ◐ | ● |

Notes:

- P-8. JIDE saves when the application calls it. It has no automatic saving. By default, BentoFX saves every five minutes when the layout has changed. An application can change the interval, or stop automatic saving altogether.
- P-11. JIDE saves, lists, loads and removes named layouts, but cannot rename one. The applications build their own dialogs and warnings.

### Separating and organizing layouts

| # | Requirement | JIDE | BentoFX |
|---|---|:---:|:---:|
| P‑17 | **Separate applications.** Several applications built on the framework can run on the same machine at the same time, each with its own stored layouts that the others do not read or overwrite. | ● | ● |
| P‑18 | **Configurable location.** The location of locally stored layouts can be changed from code, from a system property, or from an environment variable that needs no code. | ◐ | ● |
| P‑19 | **Groups.** When several users share a machine or a storage location, layouts can be put into groups, for example by user or user role, so each user can find their own. Users can create, rename and delete groups and move layouts between them, and deleting a group does not delete its layouts. | ◐ | ● |

Notes:

- P-18. JIDE's layout directory can be set from code only.

### Formats

| # | Requirement | JIDE | BentoFX |
|---|---|:---:|:---:|
| P‑20 | **Selectable format.** An application can choose the format its layouts are saved in. | ● | ● |
| P‑21 | **No rebuild to change format or storage.** An application can change the format or the storage destination its layouts use without being recompiled, for example through configuration. | ◐ | ● |
| P‑22 | **Readable formats.** A stored layout can be saved in a format people can read, for example to inspect it while developing or debugging. | ● | ● |

Notes:

- P-20. JIDE saves in its own binary format by default, and can save in its own XML format instead. The BentoFX persistence framework provides XML and JSON implementations.
- P-22. JIDE layouts are readable when saved in its XML format. The BentoFX XML and JSON formats are both readable.

### Storage

| # | Requirement | JIDE | BentoFX |
|---|---|:---:|:---:|
| P‑23 | **Several destinations.** Layouts can be stored in local files and in a database, for example for forensic analysis or to keep them with other settings already stored there. | ◐ | ● |
| P‑24 | **Remote databases.** Layouts can be stored in a remote database, so users can reach their saved layouts from any machine, not only the one they were saved on. The application can supply a storage component configured with its own connection settings, without putting credentials in system properties. | ◐ | ◐ |
| P‑25 | **Different destinations for different purposes.** An application can keep different layouts in different formats or destinations, for example the session layout in a local file and named layouts in a shared database. | ◐ | ● |

Notes:

- P-23 and P-24. JIDE writes a layout to a stream or as raw bytes, which the application stores itself. BentoFX includes file and embedded database storage. A remote database needs a storage component the application supplies.
- P-21 and P-25. JIDE's format and layout directory are set in code, so an application reads its own configuration to change them, and stores a layout itself to use a second destination.
- P-21 and P-25. BentoFX chooses the codec and storage for each save and restore by identifier, and finds their implementations at run time. Either can change without affecting the rest of the framework or the application.

### Compatibility and robustness

| # | Requirement | JIDE | BentoFX |
|---|---|:---:|:---:|
| P‑26 | **Older layouts restore.** A layout saved by an earlier version of the framework still restores. Content an older layout holds that the current version no longer uses is ignored. | ○ | ● |
| P‑27 | **Versioned format.** The stored format carries a version. A layout written by a newer version is refused with a message that names the version, rather than failing to parse. | ● | ● |
| P‑28 | **Unreadable layouts.** A stored layout that cannot be read falls back to the default layout without failing the application. It is still listed, so it can be deleted. | ● | ● |
| P‑29 | **Threading.** Layouts are captured and restored on the JavaFX Application Thread, while automatic saves can be scheduled from another thread. Shutting down never waits indefinitely for a save. | n/a | ● |
| P‑30 | **Class path and module path.** The framework works for applications on the class path, as unnamed modules, and for applications on the module path. | ○ | ● |

Notes:

- P-26 and P-27. JIDE stores a version the application sets, and treats a layout with a different version as invalid rather than restoring it.
- P-29. JIDE is a Swing framework.
- P-30. JIDE works on the class path only. Its jars have no module descriptors and split packages between them, which the module path does not allow.

### Migration from JIDE

| # | Requirement | JIDE | BentoFX |
|---|---|:---:|:---:|
| P‑31 | **Conversion from JIDE.** Layouts saved by JIDE can be converted to BentoFX layouts, so users keep their existing layouts. | n/a | ◐ |

Notes:

- P-31. Conversion has been shown to work with a separate tool built on the BentoFX public API.
