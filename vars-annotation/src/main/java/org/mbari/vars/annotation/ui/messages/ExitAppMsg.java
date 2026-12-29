package org.mbari.vars.annotation.ui.messages;

/**
 * Asks the app to exit.
 *
 * @param restart true to start the app again. Check {@link org.mbari.vars.annotation.util.AppRelauncher#isSupported()}
 *                before offering that to a user.
 * @param reason  Why the app is exiting, for the log
 */
public record ExitAppMsg(boolean restart, String reason) implements Message {
}
