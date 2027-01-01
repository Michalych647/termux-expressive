package com.termux.app.setup;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.theme.NightMode;

public final class AppTheme {

    private AppTheme() {}

    public static void applyOnStart(@NonNull Context context) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        syncNightMode(context, null);
    }

    public static void syncNightMode(@NonNull Context context, @Nullable String propertiesNightMode) {
        NightMode.setAppNightMode(NightMode.TRUE.getName());
    }

    public static void applyToActivity(@NonNull AppCompatActivity activity) {
        syncNightMode(activity, null);
        AppCompatActivityUtils.setNightMode(activity, NightMode.TRUE.getName(), true);
    }
}
