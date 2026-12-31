# VARS Annotation Display Settings

If text and buttons in VARS Annotation are too small to read comfortably, for example on a high-resolution monitor, you can enlarge the whole interface with the **Interface size** setting. You can also reduce it to fit more on a small screen. The setting changes the size of the text, buttons, icons, and annotation table in every VARS window.

## Change the interface size

1. Click the settings button (the gear icon in the toolbar) to open the **Preferences** dialog.
2. Select the **Display** tab.
3. Choose an **Interface size**: 75%, 90%, 100% (the normal size), 110%, 125%, 150%, 175%, or 200%.

    ![Display tab with the Interface size list open](assets/images/display-prefs.png)

4. Click **OK**. To leave the size as it was, click **Cancel** instead.
5. VARS asks if you want to restart, because a new size only takes effect when VARS starts.

    ![Dialog asking whether to restart now or continue](assets/images/display-restart.png)

    - **Restart**: close VARS and open it again at the new size. You will need to reopen your video.
    - **Continue**: keep working at the current size. VARS uses the new size the next time you start it.

To go back to the normal size, follow the same steps and choose **100%**.

## Good to know

- **The setting applies to this computer only.** It isn't saved with your VARS user preferences, so you can use a different size on each computer you work at.
- **A larger interface leaves less room for content.** If too little fits in the window, make the window bigger or choose a smaller size.
- **Some dialogs may be enlarged less than the rest of VARS.** This keeps a large dialog, and the buttons at the bottom of it, from running off the screen.
- **The video player is not affected.** Sharktopoda is a separate application, so this setting doesn't change its windows.

## Troubleshooting

**The size didn't change.** Quit VARS and open it again. If you clicked **Continue**, the old size stays in use until you do.

**The dialog has a Quit button instead of Restart.** VARS can't restart itself when it is run from source, for example with Gradle. Click **Quit**, then start VARS again yourself.

**"Your configuration server login was not saved."** Clicking **OK** also saves the settings on the other tabs, and the configuration server rejected your login or didn't respond. Your new interface size isn't affected. Either restart anyway with your previous login, or click **Continue** and check the **Configuration Server** tab. See the [setup guide](setup.md#add-your-configuration-server).

**"Failed to restart."** VARS is still running. Quit and open it again to use the new size.

**"Failed to save the interface size."** VARS couldn't store the setting on this computer, so the size may not change after a restart. Try setting it again. If the message comes back, contact whoever supports VARS at your organization.
