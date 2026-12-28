# Architecture

VARS Annotation is an **event-driven JavaFX desktop client**. Its panels, commands and video players talk over one event bus, and annotations, concepts and media records live in remote services.

## How the parts connect

```mermaid
flowchart TD
  UI["UI panels<br/>AppPaneController"] -->|"commands, messages"| BUS(("EventBus"))
  BUS -->|"Command, Undo, Redo"| CM["CommandManager<br/>one worker thread"]
  CM -->|"apply / unapply"| SVC["Services"]
  CM -->|"result events"| BUS
  BUS -->|"events"| AC["AppController"]
  AC -->|"updates"| DATA["Data<br/>shared UI state"]
  DATA -->|"observed by"| UI
  BUS -->|"MediaChangedEvent"| MP["MediaPlayers"]
  MP --> P["macOS, Sharktopoda 2,<br/>SHIPS, VCR"]
  SVC --> R["Annosaurus, ONI,<br/>Vampire Squid, Panoptes"]
  RZ["Raziel<br/>config server"] -.->|"endpoints at startup"| SVC
```

The diagram is simplified. `UIToolBox`, which hands the shared objects to every part, is left out.

## The main parts

- **Startup:** `App` builds everything through `Initializer`, a static class that wires objects by hand (Guice was removed because it clashed with Java modules). It then creates `AppController` and `CommandManager`, and shows the window.
- **`UIToolBox`:** the shared container passed to nearly every controller. It holds the services, event bus, UI state, config, thread pool and current media player.
- **`EventBus`:** a small RxJava wrapper. It carries *events* (something changed), *messages* (please do this) and *commands* (undoable edits).
- **`Data`:** the shared UI state, such as the loaded and selected annotations, media, user and group. `AppController` updates much of it in response to events.
- **Services:** clients for Annosaurus (annotations), ONI (concepts, users, preferences), Vampire Squid (media) and Panoptes (images). Their addresses come from the Raziel config server.
- **Video players:** plugins found with Java's `ServiceLoader`. The first one whose `canOpen(media)` says yes is used.
- **Main window:** `AppPaneController` lays it out. The annotation table is a **Swing** table embedded in JavaFX; the JavaFX version is commented out here, but the deployment editor uses one.

## Example: clicking a concept button

1. The button sends `CreateAnnotationFromConceptCmd` on the bus.
2. `CommandManager` runs it on its own thread and keeps it for undo (up to 25 steps).
3. The command asks ONI for the concept's primary name and the player for the current video time.
4. It shows the annotation at once, then saves it to Annosaurus.
5. On success, the saved copy replaces the temporary one. On failure, the temporary one is removed and an alert appears.

## Worth knowing before you change things

- **Raziel unreachable:** the app still opens, but with do-nothing services and an error dialog.
- **Undo history:** it is cleared whenever the media changes.
- **Async failures:** `CommandManager` only catches errors thrown directly, so each command must handle its own failed service calls.
- **Threads:** the bus does not switch threads for you, so UI code must move to the JavaFX thread itself.
- **Adding a player:** register it in both `module-info.java` and `META-INF/services`. The first is for the packaged app, the second for classpath runs (`./gradlew run`, tests and IDEs).

## Where to start reading

Good files to start with are `Initializer`, `AppController`, `CommandManager` and `CreateAnnotationFromConceptCmd`.
