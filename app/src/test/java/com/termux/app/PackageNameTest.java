package com.termux.app;

import static org.junit.Assert.assertEquals;

import com.termux.BuildConfig;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.TermuxConstants.TERMUX_APP;

import org.junit.Test;

/** The application id and the Java package of the classes differ, so check that constants use the right one. */
public class PackageNameTest {

    @Test
    public void packageNameIsApplicationId() {
        assertEquals(BuildConfig.APPLICATION_ID, TermuxConstants.TERMUX_PACKAGE_NAME);
        assertEquals("/data/data/" + BuildConfig.APPLICATION_ID + "/files/usr", TermuxConstants.TERMUX_PREFIX_DIR_PATH);
    }

    @Test
    public void classNamesMatchClasses() {
        assertEquals(BuildConfig.class.getName(), TERMUX_APP.BUILD_CONFIG_CLASS_NAME);
        assertEquals(TermuxActivity.class.getName(), TERMUX_APP.TERMUX_ACTIVITY_NAME);
        assertEquals(com.termux.app.activities.SettingsActivity.class.getName(), TERMUX_APP.TERMUX_SETTINGS_ACTIVITY_NAME);
        assertEquals(TermuxService.class.getName(), TERMUX_APP.TERMUX_SERVICE_NAME);
        assertEquals(RunCommandService.class.getName(), TERMUX_APP.RUN_COMMAND_SERVICE_NAME);
    }
}
