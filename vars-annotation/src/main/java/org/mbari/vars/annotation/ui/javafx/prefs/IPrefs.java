package org.mbari.vars.annotation.ui.javafx.prefs;


import java.util.concurrent.CompletableFuture;

/**
 * @author Brian Schlining
 * @since 2017-08-08T16:48:00
 */
public interface IPrefs {

    /**
     * Loads the appropriate preferences data and sets the correct fields
     * in the UI
     */
    void load();

    /**
     * Saves the preferences
     */
    void save();

    /**
     * Some settings are still being saved in the background when {@link #save()} returns. Wait for this
     * before exiting the app, or they are lost.
     *
     * @return Completes when the last save is done, exceptionally if it failed
     */
    default CompletableFuture<Void> saved() {
        return CompletableFuture.completedFuture(null);
    }
}
