package com.termux.app.activities;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.termux.R;
import com.termux.app.fragments.settings.PermissionsPreferencesFragment;
import com.termux.app.permissions.AppPermissions;
import com.termux.shared.activity.ActivityUtils;
import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.shared.theme.NightMode;

/** Shows {@link PermissionsPreferencesFragment} on first run. It can be opened again from the settings. */
public class PermissionsActivity extends AppCompatActivity {

    /** Open the screen once, unless everything essential was already allowed. */
    public static void showOnFirstRun(@NonNull Context context, @NonNull TermuxAppSharedPreferences preferences) {
        if (preferences.wasPermissionsScreenShown()) return;
        preferences.setPermissionsScreenShown(true);

        if (!AppPermissions.areEssentialsGranted(context))
            ActivityUtils.startActivity(context, new Intent(context, PermissionsActivity.class));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AppCompatActivityUtils.setNightMode(this, NightMode.getAppNightMode().getName(), true);

        setContentView(R.layout.activity_settings);
        if (savedInstanceState == null) {
            getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.settings, new PermissionsPreferencesFragment())
                .commit();
        }

        AppCompatActivityUtils.setToolbar(this, com.termux.shared.R.id.toolbar);
        AppCompatActivityUtils.setShowBackButtonInActionBar(this, true);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

}
