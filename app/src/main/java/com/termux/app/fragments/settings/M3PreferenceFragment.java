package com.termux.app.fragments.settings;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.app.ui.M3ListPreferenceDialog;

public abstract class M3PreferenceFragment extends PreferenceFragmentCompat {

    @Override
    public void onDisplayPreferenceDialog(Preference preference) {
        if (!M3ListPreferenceDialog.show(this, preference)) super.onDisplayPreferenceDialog(preference);
    }
}
