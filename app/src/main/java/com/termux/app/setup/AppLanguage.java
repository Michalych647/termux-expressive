package com.termux.app.setup;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

public final class AppLanguage {

    public static final String RUSSIAN = "ru";
    public static final String ENGLISH = "en";

    private static final String PREFS_NAME = "termux_app_language";
    private static final String KEY_LANGUAGE = "language";

    private AppLanguage() {}

    @NonNull
    public static String get(@NonNull Context context) {
        String value = prefs(context).getString(KEY_LANGUAGE, null);
        if (RUSSIAN.equals(value) || ENGLISH.equals(value)) return value;
        return Locale.getDefault().getLanguage().equals(RUSSIAN) ? RUSSIAN : ENGLISH;
    }

    public static void apply(@NonNull Context context) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(get(context)));
    }

    public static void set(@NonNull Context context, @NonNull String language) {
        prefs(context).edit().putString(KEY_LANGUAGE, language).commit();
        apply(context);
    }

    @NonNull
    public static Context localized(@NonNull Context context) {
        Configuration configuration = new Configuration(context.getResources().getConfiguration());
        configuration.setLocale(new Locale(get(context)));
        return context.createConfigurationContext(configuration);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
