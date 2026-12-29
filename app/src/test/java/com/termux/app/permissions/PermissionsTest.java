package com.termux.app.permissions;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.R;
import com.termux.app.activities.PermissionsActivity;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class PermissionsTest {

    private static final String[] STORAGE = {
        Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE};

    private Application mApplication;

    @Before
    public void setUp() {
        mApplication = RuntimeEnvironment.getApplication();
        Shadows.shadowOf(mApplication).denyPermissions(STORAGE);
    }

    private void setBatteryOptimizationIgnored(boolean ignored) {
        Shadows.shadowOf(mApplication.getSystemService(PowerManager.class))
            .setIgnoringBatteryOptimizations(mApplication.getPackageName(), ignored);
    }

    private static Preference find(PermissionsActivity activity, String key) {
        PreferenceFragmentCompat fragment =
            (PreferenceFragmentCompat) activity.getSupportFragmentManager().findFragmentById(R.id.settings);
        Preference preference = fragment.findPreference(key);
        assertNotNull(key, preference);
        return preference;
    }

    @Test
    public void allowEssentialsAsksForEachMissingPermission() {
        PermissionsActivity activity = Robolectric.setupActivity(PermissionsActivity.class);
        ShadowActivity shadow = Shadows.shadowOf(activity);

        find(activity, "permissions_allow_essentials").performClick();
        ShadowActivity.IntentForResult battery = shadow.getNextStartedActivityForResult();
        assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, battery.intent.getAction());
        assertEquals(Uri.parse("package:" + mApplication.getPackageName()), battery.intent.getData());
        assertNull(shadow.getLastRequestedPermission());

        // Notifications are already allowed, so storage is next even if the battery prompt was declined
        shadow.receiveResult(battery.intent, 0, null);
        assertNotNull(shadow.getLastRequestedPermission());
        assertArrayEquals(STORAGE, shadow.getLastRequestedPermission().requestedPermissions);
    }

    @Test
    public void singleRowDoesNotAskForTheRest() {
        PermissionsActivity activity = Robolectric.setupActivity(PermissionsActivity.class);
        ShadowActivity shadow = Shadows.shadowOf(activity);

        find(activity, "permission_background").performClick();
        shadow.receiveResult(shadow.getNextStartedActivityForResult().intent, 0, null);
        assertNull(shadow.getLastRequestedPermission());
        assertNull(shadow.getNextStartedActivityForResult());
    }

    @Test
    public void essentialsNeedBatteryAndStorage() {
        assertFalse(AppPermissions.areEssentialsGranted(mApplication));
        setBatteryOptimizationIgnored(true);
        assertFalse(AppPermissions.areEssentialsGranted(mApplication));
        Shadows.shadowOf(mApplication).grantPermissions(STORAGE);
        assertTrue(AppPermissions.areEssentialsGranted(mApplication));

        PermissionsActivity activity = Robolectric.setupActivity(PermissionsActivity.class);
        assertEquals(activity.getString(R.string.permissions_essentials_granted_title),
            find(activity, "permissions_allow_essentials").getTitle().toString());
    }

    @Test
    public void screenOpensOnlyOnFirstRun() {
        TermuxAppSharedPreferences preferences = TermuxAppSharedPreferences.build(mApplication);
        Activity activity = Robolectric.buildActivity(Activity.class).get();
        PermissionsActivity.showOnFirstRun(activity, preferences);
        Intent started = Shadows.shadowOf(activity).getNextStartedActivity();
        assertEquals(PermissionsActivity.class.getName(), started.getComponent().getClassName());

        PermissionsActivity.showOnFirstRun(activity, preferences);
        assertNull(Shadows.shadowOf(activity).getNextStartedActivity());
    }

    @Test
    public void childProcessCommandDependsOnAndroidVersion() {
        assertTrue(AppPermissions.getChildProcessLimitCommand(31).contains("max_phantom_processes"));
        assertEquals("adb shell settings put global settings_enable_monitor_phantom_procs false",
            AppPermissions.getChildProcessLimitCommand(33));
    }

    @Test
    public void batteryGuideUsesVendorPageIfThereIsOne() {
        assertEquals("https://dontkillmyapp.com/xiaomi", AppPermissions.getBatteryGuideUrl("Xiaomi"));
        assertEquals("https://dontkillmyapp.com/", AppPermissions.getBatteryGuideUrl("Unknown Maker"));
        assertEquals("https://dontkillmyapp.com/", AppPermissions.getBatteryGuideUrl(null));
    }

}
