package com.termux.app.permissions;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Environment;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationManagerCompat;

import com.termux.shared.android.FeatureFlagUtils;
import com.termux.shared.android.PermissionUtils;
import com.termux.shared.android.PhantomProcessUtils;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Checks for what the app needs from the user to keep running in the background and to reach files. */
public final class AppPermissions {

    private static final String BATTERY_GUIDE_URL = "https://dontkillmyapp.com/";

    /** Vendors that have their own page at {@link #BATTERY_GUIDE_URL}. */
    private static final List<String> BATTERY_GUIDE_VENDORS = Arrays.asList(
        "asus", "blackview", "google", "htc", "huawei", "lenovo", "meizu", "motorola", "nokia", "oneplus",
        "oppo", "realme", "samsung", "sony", "tecno", "ulefone", "unihertz", "vivo", "wiko", "xiaomi");

    private AppPermissions() {}

    /** Whether the user set the battery usage of the app to "Restricted", which overrides any exemption. */
    public static boolean isBackgroundRestricted(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false;
        ActivityManager activityManager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        return activityManager != null && activityManager.isBackgroundRestricted();
    }

    public static boolean canRunInBackground(@NonNull Context context) {
        return PermissionUtils.checkIfBatteryOptimizationsDisabled(context) && !isBackgroundRestricted(context);
    }

    public static boolean canShowNotifications(@NonNull Context context) {
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    /** Whether files on the internal shared storage can be read and written. */
    public static boolean canAccessStorage(@NonNull Context context) {
        return PermissionUtils.checkStoragePermission(context, PermissionUtils.isLegacyExternalStoragePossible(context))
            || canManageAllFiles();
    }

    /** All files access is also needed to write to SD cards and USB drives. */
    public static boolean isManageAllFilesSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R;
    }

    public static boolean canManageAllFiles() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager();
    }

    public static boolean areEssentialsGranted(@NonNull Context context) {
        return canRunInBackground(context) && canShowNotifications(context) && canAccessStorage(context);
    }



    public static boolean canUseBackgroundData(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return true;
        ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        return connectivityManager == null ||
            connectivityManager.getRestrictBackgroundStatus() != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED;
    }

    public static boolean canInstallPackages(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true;
        return context.getPackageManager().canRequestPackageInstalls();
    }



    /** Android 12 and higher kill child processes of apps if there are too many or if they use too much CPU. */
    public static boolean hasChildProcessLimit() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
    }

    /**
     * Whether the child process limit is known to be off. This reads a feature flag with reflection,
     * and does not know about the {@code device_config} value used on Android 12.
     */
    public static boolean isChildProcessLimitOff(@NonNull Context context) {
        return !hasChildProcessLimit() ||
            PhantomProcessUtils.getFeatureFlagMonitorPhantomProcsValueString(context) == FeatureFlagUtils.FeatureFlagValue.FALSE;
    }

    /** The adb command that turns the child process limit off for an Android version. */
    @NonNull
    public static String getChildProcessLimitCommand(int sdkInt) {
        return sdkInt <= Build.VERSION_CODES.S ?
            "adb shell device_config put activity_manager max_phantom_processes 2147483647" :
            "adb shell settings put global " + PhantomProcessUtils.FEATURE_FLAG_SETTINGS_ENABLE_MONITOR_PHANTOM_PROCS + " false";
    }

    /** The page that explains how to stop the battery saver of a phone maker from killing apps. */
    @NonNull
    public static String getBatteryGuideUrl(String manufacturer) {
        String vendor = manufacturer == null ? "" : manufacturer.trim().toLowerCase(Locale.ROOT);
        return BATTERY_GUIDE_URL + (BATTERY_GUIDE_VENDORS.contains(vendor) ? vendor : "");
    }

}
