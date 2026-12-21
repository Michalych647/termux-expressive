package com.termux.app.ui;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class M3ListPreferenceDialog {

    private M3ListPreferenceDialog() {}

    public static boolean show(@NonNull Fragment fragment, @NonNull Preference preference) {
        if (!(preference instanceof ListPreference) || fragment.getContext() == null) return false;
        final ListPreference list = (ListPreference) preference;
        final CharSequence[] entries = list.getEntries();
        final CharSequence[] values = list.getEntryValues();
        if (entries == null || values == null) return false;

        CharSequence title = list.getDialogTitle();
        if (title == null) title = list.getTitle();

        new MaterialAlertDialogBuilder(fragment.requireContext())
            .setTitle(title)
            .setSingleChoiceItems(entries, list.findIndexOfValue(list.getValue()), (dialog, which) -> {
                String value = values[which].toString();
                if (list.callChangeListener(value)) list.setValue(value);
                dialog.dismiss();
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
        return true;
    }
}
