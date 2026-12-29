package com.termux.app.fragments.settings;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Keep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.termux.R;
import com.termux.app.TermuxInstaller;
import com.termux.app.permissions.AppPermissions;
import com.termux.shared.android.PermissionUtils;
import com.termux.shared.interact.ShareUtils;
import com.termux.shared.logger.Logger;

/** Lists what the app needs from the user, shows what is already allowed and opens the matching system prompt. */
@Keep
public class PermissionsPreferencesFragment extends PreferenceFragmentCompat {

    private static final String LOG_TAG = "PermissionsPreferencesFragment";

    private static final String ARG_NEXT_ESSENTIAL = "next_essential";

    private static final int ESSENTIAL_BACKGROUND = 0;
    private static final int ESSENTIAL_NOTIFICATIONS = 1;
    private static final int ESSENTIAL_STORAGE = 2;
    private static final int ESSENTIALS_DONE = 3;

    /** The essential to ask for when the current system prompt closes, if asking for one after the other. */
    private int mNextEssential = ESSENTIALS_DONE;

    /** If the storage prompt could be explained before it was requested, so it was denied only once. */
    private boolean mStorageRationaleBefore;

    /** If storage access was missing when last checked, to set up ~/storage once it is allowed. */
    private boolean mStorageWasMissing;

    private final ActivityResultLauncher<Intent> mSettingsLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> requestNextEssential());

    private final ActivityResultLauncher<String[]> mStorageLauncher =
        registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> onStorageResult());

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        if (savedInstanceState != null)
            mNextEssential = savedInstanceState.getInt(ARG_NEXT_ESSENTIAL, ESSENTIALS_DONE);

        setPreferencesFromResource(R.xml.permissions_preferences, rootKey);

        onClick("permissions_allow_essentials", () -> {
            mNextEssential = ESSENTIAL_BACKGROUND;
            requestNextEssential();
        });
        onClick("permission_background", this::requestBackground);
        onClick("permission_notifications", this::requestNotifications);
        onClick("permission_storage", this::requestStorage);
        onClick("permission_all_files", this::requestAllFiles);
        onClick("permission_overlay", () -> openSettings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
        onClick("permission_background_data", () -> openSettings(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS));
        onClick("permission_install", () -> openSettings(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES));
        onClick("permission_child_processes", this::showChildProcessLimitHelp);
        onClick("permission_battery_guide", () ->
            ShareUtils.openUrl(requireContext(), AppPermissions.getBatteryGuideUrl(Build.MANUFACTURER)));

        // These prompts do not exist on older Android versions, where nothing needs to be allowed
        setVisible("permission_background", Build.VERSION.SDK_INT >= Build.VERSION_CODES.M);
        setVisible("permission_all_files", AppPermissions.isManageAllFilesSupported());
        setVisible("permission_overlay", Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q);
        setVisible("permission_background_data", Build.VERSION.SDK_INT >= Build.VERSION_CODES.N);
        setVisible("permission_install", Build.VERSION.SDK_INT >= Build.VERSION_CODES.O);
        setVisible("permission_child_processes", AppPermissions.hasChildProcessLimit());
    }

    @Override
    public void onResume() {
        super.onResume();
        updateStatus();

        // Storage can be allowed with the prompt or in the system settings, and both end up here
        boolean storageMissing = !AppPermissions.canAccessStorage(requireContext());
        if (mStorageWasMissing && !storageMissing) {
            TermuxInstaller.setupStorageSymlinksIfMissing(requireContext().getApplicationContext());
            Logger.showToast(requireContext(), getString(R.string.permission_storage_granted), true);
        }
        mStorageWasMissing = storageMissing;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(ARG_NEXT_ESSENTIAL, mNextEssential);
    }



    private void updateStatus() {
        Context context = requireContext();

        boolean essentialsGranted = AppPermissions.areEssentialsGranted(context);
        Preference essentials = findPreference("permissions_allow_essentials");
        if (essentials != null) {
            essentials.setTitle(essentialsGranted ? R.string.permissions_essentials_granted_title : R.string.permissions_allow_essentials_title);
            essentials.setSummary(essentialsGranted ? R.string.permissions_essentials_granted_summary : R.string.permissions_allow_essentials_summary);
            essentials.setIcon(essentialsGranted ? R.drawable.rt_ic_check : R.drawable.rt_ic_missing);
            essentials.setSelectable(!essentialsGranted);
        }

        setStatus("permission_background", AppPermissions.canRunInBackground(context), true);
        setSummary("permission_background", AppPermissions.isBackgroundRestricted(context) ?
            R.string.permission_background_restricted_summary : R.string.permission_background_summary);
        setStatus("permission_notifications", AppPermissions.canShowNotifications(context), true);
        setStatus("permission_storage", AppPermissions.canAccessStorage(context), true);

        setStatus("permission_all_files", AppPermissions.canManageAllFiles(), false);
        setStatus("permission_overlay", PermissionUtils.checkDisplayOverOtherAppsPermission(context), false);
        setStatus("permission_background_data", AppPermissions.canUseBackgroundData(context), false);
        setStatus("permission_install", AppPermissions.canInstallPackages(context), false);

        boolean childProcessLimitOff = AppPermissions.isChildProcessLimitOff(context);
        setStatus("permission_child_processes", childProcessLimitOff, false);
        setSummary("permission_child_processes", childProcessLimitOff ?
            R.string.permission_child_processes_off_summary : R.string.permission_child_processes_summary);
        setStatus("permission_battery_guide", false, false);
    }

    private void setStatus(String key, boolean granted, boolean essential) {
        Preference preference = findPreference(key);
        if (preference != null)
            preference.setIcon(granted ? R.drawable.rt_ic_check : essential ? R.drawable.rt_ic_missing : R.drawable.rt_ic_optional);
    }

    private void setSummary(String key, @StringRes int summary) {
        Preference preference = findPreference(key);
        if (preference != null) preference.setSummary(summary);
    }

    private void setVisible(String key, boolean visible) {
        Preference preference = findPreference(key);
        if (preference != null) preference.setVisible(visible);
    }

    private void onClick(String key, Runnable action) {
        Preference preference = findPreference(key);
        if (preference == null) return;
        preference.setOnPreferenceClickListener(p -> {
            // Tapping a single row must not continue an earlier run through all of them
            mNextEssential = ESSENTIALS_DONE;
            action.run();
            return true;
        });
    }



    /** Ask for the next essential that is missing. Called again each time a system prompt closes. */
    private void requestNextEssential() {
        Context context = requireContext();
        while (mNextEssential < ESSENTIALS_DONE) {
            switch (mNextEssential++) {
                case ESSENTIAL_BACKGROUND:
                    if (AppPermissions.canRunInBackground(context)) break;
                    requestBackground();
                    return;
                case ESSENTIAL_NOTIFICATIONS:
                    if (AppPermissions.canShowNotifications(context)) break;
                    requestNotifications();
                    return;
                case ESSENTIAL_STORAGE:
                    if (AppPermissions.canAccessStorage(context)) break;
                    requestStorage();
                    return;
            }
        }
    }

    @SuppressLint("BatteryLife")
    private void requestBackground() {
        if (AppPermissions.isBackgroundRestricted(requireContext()) || AppPermissions.canRunInBackground(requireContext()))
            openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        else
            openSettings(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
    }

    /**
     * Android only lets apps that target Android 13 or higher ask with a prompt of their own. For
     * this app, the system asks once when it is first opened, so go to the settings after that.
     */
    private void requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            launchSettings(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName()));
        } else {
            openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        }
    }

    private void requestStorage() {
        Context context = requireContext();
        if (AppPermissions.canAccessStorage(context)) {
            openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        } else if (PermissionUtils.isLegacyExternalStoragePossible(context)) {
            mStorageRationaleBefore = shouldShowRequestPermissionRationale(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            mStorageLauncher.launch(new String[]{
                Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE});
        } else {
            requestAllFiles();
        }
    }

    private void onStorageResult() {
        Context context = requireContext();
        if (!AppPermissions.canAccessStorage(context) && !mStorageRationaleBefore && !shouldShowRequestPermissionRationale(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            // Android does not show the prompt again after it was denied for good
            openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            return;
        }
        requestNextEssential();
    }

    private void requestAllFiles() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
            openSettings(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
    }



    private void showChildProcessLimitHelp() {
        Context context = requireContext();
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
            .setTitle(R.string.permission_child_processes_title)
            .setNegativeButton(android.R.string.cancel, null);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            builder.setMessage(R.string.permission_child_processes_developer_message)
                .setPositiveButton(R.string.permission_child_processes_open_developer_options, (dialog, which) ->
                    launchSettings(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)));
        } else {
            String command = AppPermissions.getChildProcessLimitCommand(Build.VERSION.SDK_INT);
            builder.setMessage(getString(Build.VERSION.SDK_INT <= Build.VERSION_CODES.S ?
                    R.string.permission_child_processes_adb_android_12_message : R.string.permission_child_processes_adb_message, command))
                .setPositiveButton(R.string.permission_child_processes_copy_command, (dialog, which) ->
                    ShareUtils.copyTextToClipboard(context, command, getString(R.string.permission_child_processes_command_copied)));
        }

        builder.show();
    }



    /** Open a system settings page for this app. */
    private void openSettings(@NonNull String action) {
        launchSettings(new Intent(action, Uri.parse("package:" + requireContext().getPackageName())));
    }

    /** Open a system settings page, or the app info if this phone does not have that page. */
    private void launchSettings(@NonNull Intent intent) {
        if (launch(intent) == null) return;

        Exception e = launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:" + requireContext().getPackageName())));
        if (e != null) Logger.showToast(requireContext(), e.getMessage(), true);
    }

    @Nullable
    private Exception launch(@NonNull Intent intent) {
        try {
            mSettingsLauncher.launch(intent);
            return null;
        } catch (Exception e) {
            // ActivityNotFoundException, or SecurityException on some vendor builds
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to open " + intent.getAction(), e);
            return e;
        }
    }

}
