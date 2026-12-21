package com.termux.app.setup;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.theme.NightMode;

import com.termux.shared.termux.settings.properties.TermuxAppSharedProperties;
import com.termux.shared.termux.theme.TermuxThemeUtils;

public final class AppTheme {

    public static final String SYSTEM = "system";
    public static final String LIGHT = "light";
    public static final String DARK = "dark";

    private static final String PREFS_NAME = "termux_app_theme";
    private static final String KEY_MODE = "mode";

    private AppTheme() {}

    @NonNull
    public static String get(@NonNull Context context) {
        String value = prefs(context).getString(KEY_MODE, SYSTEM);
        return LIGHT.equals(value) || DARK.equals(value) ? value : SYSTEM;
    }

    public static void applyOnStart(@NonNull Context context) {
        String mode = get(context);
        if (!SYSTEM.equals(mode)) AppCompatDelegate.setDefaultNightMode(toNightMode(mode));
        syncNightMode(context, null);
    }

    public static void syncNightMode(@NonNull Context context, @Nullable String propertiesNightMode) {
        String mode = get(context);
        if (LIGHT.equals(mode)) {
            NightMode.setAppNightMode(NightMode.FALSE.getName());
        } else if (DARK.equals(mode)) {
            NightMode.setAppNightMode(NightMode.TRUE.getName());
        } else if (propertiesNightMode != null) {
            NightMode.setAppNightMode(propertiesNightMode);
        } else {
            TermuxAppSharedProperties properties = TermuxAppSharedProperties.getProperties();
            NightMode.setAppNightMode(properties != null ? properties.getNightMode() : null);
        }
    }

    public static void applyToActivity(@NonNull AppCompatActivity activity) {
        syncNightMode(activity, null);
        AppCompatActivityUtils.setNightMode(activity, NightMode.getAppNightMode().getName(), true);
    }

    public static void set(@NonNull Context context, @NonNull String mode) {
        prefs(context).edit().putString(KEY_MODE, mode).commit();
        syncNightMode(context, null);
        if (SYSTEM.equals(mode)) {
            TermuxAppSharedProperties properties = TermuxAppSharedProperties.getProperties();
            String name = properties != null ? properties.getNightMode() : null;
            if (properties != null) TermuxThemeUtils.setAppNightMode(name);
            NightMode resolved = name == null ? null : NightMode.modeOf(name);
            AppCompatDelegate.setDefaultNightMode(resolved != null ? resolved.getMode() : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        } else {
            AppCompatDelegate.setDefaultNightMode(toNightMode(mode));
        }
    }

    private static int toNightMode(String mode) {
        return DARK.equals(mode) ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
