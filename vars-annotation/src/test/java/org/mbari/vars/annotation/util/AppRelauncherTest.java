package org.mbari.vars.annotation.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class AppRelauncherTest {

    @Test
    public void notSupportedOutsideOfAPackagedApp() {
        assertEquals(Optional.empty(), AppRelauncher.command(null, "Mac OS X"));
        assertEquals(Optional.empty(), AppRelauncher.command("", "Linux"));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS) // Uses the other path separator
    public void opensTheBundleOnMacOS() {
        assertEquals(Optional.of(List.of("/usr/bin/open", "-n", "/Applications/VARS Annotation.app")),
                AppRelauncher.command("/Applications/VARS Annotation.app/Contents/MacOS/VARS Annotation", "Mac OS X"));
    }

    @Test
    public void runsTheLauncherElsewhere() {
        var linux = "/opt/vars-annotation/bin/VARS Annotation";
        assertEquals(Optional.of(List.of(linux)), AppRelauncher.command(linux, "Linux"));
        var windows = "C:\\Program Files\\VARS Annotation\\VARS Annotation.exe";
        assertEquals(Optional.of(List.of(windows)), AppRelauncher.command(windows, "Windows 11"));
    }
}
