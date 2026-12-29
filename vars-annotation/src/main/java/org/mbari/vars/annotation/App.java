package org.mbari.vars.annotation;


import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

import javafx.scene.control.Label;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import org.mbari.vars.annotation.etc.jdk.Loggers;
import org.mbari.vars.annotation.etc.jdk.logging.Levels;
import org.mbari.vars.annotation.services.ServiceConfigurationException;
import org.mbari.vars.annotation.services.raziel.Raziel;
import org.mbari.vars.annotation.ui.AppController;
import org.mbari.vars.annotation.ui.Initializer;
import org.mbari.vars.annotation.ui.UIToolBox;
import org.mbari.vars.annotation.ui.commands.CommandManager;
import org.mbari.vars.annotation.ui.events.ForceRedrawEvent;
import org.mbari.vars.annotation.ui.javafx.prefs.PreferencesDialogController;
import org.mbari.vars.annotation.ui.messages.ExitAppMsg;
import org.mbari.vars.annotation.ui.messages.ShowNonfatalErrorAlert;
import org.mbari.vars.annotation.ui.javafx.splash.SplashMessage;
import org.mbari.vars.annotation.ui.javafx.splash.SplashPreloader;
import org.mbari.vars.annotation.ui.util.JFXUtilities;
import org.mbari.vars.annotation.util.ActiveAppBeacon;
import org.mbari.vars.annotation.util.ActiveAppPinger;
import org.mbari.vars.annotation.util.AppRelauncher;


import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Paths;
import java.text.MessageFormat;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * This is the main entry point for the vars-annotation application
 *
 */
public class App extends Application {

    private UIToolBox toolBox;

    private static final Collection<Integer> BEACON_PORTS = List.of(4002, 4121, 5097, 6238, 6609,
            7407, 8169, 9069, 9669, 16569);
    private static final String BEACON_MESSAGE = "VARS Annotation (M3)";
    private static ActiveAppBeacon activeAppBeacon;
    private static Loggers log;
    private AppController appController;
    private CommandManager commandManager;

    private static final String WIDTH_KEY = "stage-width";
    private static final String HEIGHT_KEY = "stage-height";

    public static void main(String[] args) throws Exception {
        System.getProperties().setProperty("user.timezone", "UTC");
        setupLogging();
        log = new Loggers(App.class);
        //Log uncaught Exceptions
        Thread.setDefaultUncaughtExceptionHandler((thread, ex) -> {
            log.atError().withCause(ex).log("Exception in thread [" + thread.getName() + "]");
        });
        // Log every JVM shutdown. If a user reports a crash and the log has no shutdown line,
        // the process was killed outright (SIGKILL, e.g. macOS memory pressure), not exited.
        var startMillis = System.currentTimeMillis();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            var uptimeSecs = (System.currentTimeMillis() - startMillis) / 1000;
            log.atInfo().log("JVM shutting down after " + uptimeSecs + "s of uptime");
        }, "vars-shutdown-logger"));
        // Show a splash screen while init() runs. Application.launch reads this property.
        System.setProperty("javafx.preloader", SplashPreloader.class.getName());
        launch(args);
    }


    @Override
    public void init() throws Exception {
        super.init();
        // The toolbox (and its i18n bundle) doesn't exist yet, so load the bundle directly
        var i18n = ResourceBundle.getBundle("i18n", Locale.getDefault());
        // Name the server so a slow start at least says what it's waiting on
        var connectingMsg = Raziel.LoginFile.load()
                .map(f -> MessageFormat.format(i18n.getString("splash.status.connecting"), f.url().getHost()))
                .orElse(i18n.getString("splash.status.services"));
        notifyPreloader(new SplashMessage(connectingMsg));
        toolBox = Initializer.getToolBox();
        notifyPreloader(new SplashMessage(i18n.getString("splash.status.ui")));
        appController = new AppController(toolBox);
        commandManager = new CommandManager();
    }

    @Override
    public void start(final Stage primaryStage) throws Exception {

        if (ActiveAppPinger.pingAll(BEACON_PORTS, BEACON_MESSAGE)) {
            // Must show stage before showing alert
            primaryStage.setScene(new Scene(new Label("VARS ...")));
            primaryStage.show();
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.initOwner(primaryStage);
            // TODO alert params should be in i18n prop file
            alert.setTitle("VARS Information");
            alert.setHeaderText("VARS is already running");
            alert.setContentText("An instance of VARS is already running. Exiting ...");
            alert.getDialogPane().getStylesheets().addAll(toolBox.getStylesheets());
            alert.showAndWait();
            exit(0, "another instance is already running");
        }
        else if (Initializer.getSettingsDirectory() == null) {
            // Must show stage before showing alert
            primaryStage.setScene(new Scene(new Label("VARS ...")));
            primaryStage.show();
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.initOwner(primaryStage);
            // TODO alert params should be in i18n prop file
            alert.setTitle("VARS Error");
            alert.setHeaderText("Unable to create a settings directory ");
            alert.setContentText("VARS failed to create a directory for writing temporary information.");
            alert.getDialogPane().getStylesheets().addAll(toolBox.getStylesheets());
            alert.showAndWait();
            exit(-1, "unable to create a settings directory");
        }
        else {
            activeAppBeacon = new ActiveAppBeacon(BEACON_PORTS, BEACON_MESSAGE);
        }

        primaryStage.setScene(appController.getScene());
        toolBox.primaryStageProperty().set(primaryStage);
        final Class clazz = getClass();

        // Load size from local prefs
        JFXUtilities.loadStageSize(primaryStage, clazz);
        primaryStage.setOnCloseRequest(e -> {
            // Save size on exit
            JFXUtilities.saveStageSize(primaryStage, clazz);
            exit(0, "main window closed");
        });

        toolBox.getEventBus()
                .toObserverable()
                .ofType(ForceRedrawEvent.class)
                .subscribe(e -> {
                    var width = primaryStage.getWidth();
                    toolBox.getExecutorService().submit(() -> {
                        Platform.runLater(() -> {
                            primaryStage.setWidth(width + 1);
                        });
                        // Let the UI thread catch up and redraw
                        try {
                            Thread.sleep(100);
                        } catch (InterruptedException ex) {
                            // no-op
                        }
                        Platform.runLater(() -> {
                            primaryStage.setWidth(width);
                        });
                    });
                });

        toolBox.getEventBus()
                .toObserverable()
                .ofType(ExitAppMsg.class)
                .subscribe(msg -> Platform.runLater(() -> exit(primaryStage, msg)));

        primaryStage.show();

        // If the configuration server couldn't be reached, every service is a no-op, so the
        // app would look normal but do nothing. Tell the user and offer a way out. runLater
        // lets the main window paint first so the alert has something behind it.
        Initializer.getServiceConfigurationError()
                .ifPresent(e -> Platform.runLater(() -> showServiceConfigurationAlert(primaryStage, e)));
    }

    @Override
    public void stop() throws Exception {
        // Reached via Platform.exit(), including Cmd-Q from the macOS app menu
        log.atInfo().log("JavaFX application stopping");
        super.stop();
    }

    /**
     * Logs why the app is exiting, then exits. Use this instead of calling System.exit
     * directly so every intentional exit is recorded in the log.
     */
    private static void exit(int status, String reason) {
        log.atInfo().log("Exiting VARS Annotation (status " + status + "): " + reason);
        Platform.exit();
        System.exit(status);
    }

    private void exit(Stage primaryStage, ExitAppMsg msg) {
        JFXUtilities.saveStageSize(primaryStage, getClass());
        if (msg.restart() && !relaunch()) {
            return; // Keep running, the user can still quit
        }
        exit(0, msg.reason());
    }

    /**
     * Starts another copy of the app, which takes over once this one exits.
     * @return false if that failed. The user has been told.
     */
    private boolean relaunch() {
        try {
            // The new copy might read these before this one has exited, which is when they'd be written
            Preferences.userNodeForPackage(getClass()).flush();
        }
        catch (BackingStoreException e) {
            log.atWarn().withCause(e).log("Failed to save the window size before restarting");
        }

        // Otherwise the new copy finds this one and refuses to start
        activeAppBeacon.kill();
        try {
            AppRelauncher.relaunch();
            return true;
        }
        catch (IOException e) {
            log.atError().withCause(e).log("Failed to restart");
            activeAppBeacon = new ActiveAppBeacon(BEACON_PORTS, BEACON_MESSAGE);
            toolBox.getEventBus().send(ShowNonfatalErrorAlert.from("app.restart.error", e, toolBox.getI18nBundle()));
            return false;
        }
    }

    private void showServiceConfigurationAlert(Stage primaryStage, ServiceConfigurationException e) {
        var i18n = toolBox.getI18nBundle();
        var url = e.getUrl().map(Object::toString).orElse("");
        var reasonKey = switch (e.getReason()) {
            case NOT_CONFIGURED -> "app.services.error.reason.notconfigured";
            case TIMED_OUT -> "app.services.error.reason.timeout";
            case UNREACHABLE -> "app.services.error.reason.unreachable";
            case UNKNOWN_HOST -> "app.services.error.reason.unknownhost";
            case NO_SERVICES -> "app.services.error.reason.noservices";
            case OTHER -> "app.services.error.reason.other";
        };
        var content = MessageFormat.format(i18n.getString(reasonKey), url)
                + "\n\n" + i18n.getString("app.services.error.hint");

        var openSettings = new ButtonType(i18n.getString("app.services.error.button.settings"), ButtonBar.ButtonData.OK_DONE);
        var quit = new ButtonType(i18n.getString("app.services.error.button.quit"), ButtonBar.ButtonData.CANCEL_CLOSE);

        var alert = new Alert(Alert.AlertType.ERROR, content, openSettings, quit);
        alert.initOwner(primaryStage);
        alert.setTitle(i18n.getString("app.services.error.title"));
        alert.setHeaderText(i18n.getString("app.services.error.header"));
        alert.getDialogPane().getStylesheets().addAll(toolBox.getStylesheets());

        var choice = alert.showAndWait().orElse(quit);
        if (choice == openSettings) {
            // The Raziel tab is first. Saving it reloads the services (ReloadServicesMsg),
            // so the user can fix the connection without restarting.
            new PreferencesDialogController(toolBox).show();
        }
        else {
            JFXUtilities.saveStageSize(primaryStage, getClass());
            exit(0, "user chose Quit on the service configuration alert");
        }
    }


    private static void setupLogging() {
        // COnfigure JDK logging
        try (InputStream is = App.class.getResourceAsStream("/logging.properties")) {
            LogManager.getLogManager().readConfiguration(is);
        }
        catch (Exception e){
            System.err.println("Failed to initialize logging: " +
                    e.getClass() + " -> " + e.getLocalizedMessage());
        }

        var logbackLevel = System.getenv("LOGBACK_LEVEL");
        if (logbackLevel != null) {

            var logLevel = Levels.parseLogLevel(logbackLevel);

            // 2. Access the Root Logger
            Logger rootLogger = LogManager.getLogManager().getLogger("");
            rootLogger.setLevel(logLevel);

            // 3. Update all existing handlers (like the default ConsoleHandler)
            for (Handler handler : rootLogger.getHandlers()) {
                handler.setLevel(logLevel);
            }

            System.out.println("Global log level set to: " + rootLogger.getLevel());
        }

        // Include the version so logs sent in by users identify the exact build
        new Loggers(App.class).info("Starting VARS Annotation " + AppVersion.version());

        // Create directory to write logs to
        var varsDir = Initializer.getSettingsDirectory();
        var varsLogDir = Paths.get(varsDir.normalize().toString(), "logs");
        var createdDir = Initializer.createDirectory(varsLogDir);
        if (createdDir == null) {
            log.atWarn().log("Failed to create " + varsLogDir);
        }
    }

}
