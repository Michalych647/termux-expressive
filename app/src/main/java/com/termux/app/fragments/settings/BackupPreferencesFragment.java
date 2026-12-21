package com.termux.app.fragments.settings;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Keep;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.R;
import com.termux.app.backup.BackupActivity;

@Keep
public class BackupPreferencesFragment extends com.termux.app.fragments.settings.M3PreferenceFragment {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getContext();
        if (context == null) return;

        setPreferencesFromResource(R.xml.backup_preferences, rootKey);

        Preference backup = findPreference("backup_create");
        if (backup != null) {
            backup.setOnPreferenceClickListener(preference -> {
                startActivity(BackupActivity.createIntent(context, BackupActivity.MODE_BACKUP, null));
                return true;
            });
        }

        Preference restore = findPreference("backup_restore");
        if (restore != null) {
            restore.setOnPreferenceClickListener(preference -> {
                startActivity(BackupActivity.createIntent(context, BackupActivity.MODE_RESTORE, null));
                return true;
            });
        }
    }

}
