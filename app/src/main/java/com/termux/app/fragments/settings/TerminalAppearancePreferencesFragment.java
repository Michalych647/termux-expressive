package com.termux.app.fragments.settings;

import android.content.Context;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Keep;
import androidx.fragment.app.FragmentActivity;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.termux.R;
import com.termux.app.setup.AppTheme;
import com.termux.app.ui.M3SliderPreference;
import com.termux.app.setup.TerminalAppearance;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.app.ui.M3ListPreferenceDialog;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Keep
public class TerminalAppearancePreferencesFragment extends com.termux.app.fragments.settings.M3PreferenceFragment {

    private TerminalAppearance.Choices mChoices;
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = getContext();
        if (context == null) return;

        setPreferencesFromResource(R.xml.appearance_preferences, rootKey);
        mChoices = TerminalAppearance.loadChoices(context);

        ListPreference scheme = findPreference("appearance_color_scheme");
        if (scheme != null) {
            List<CharSequence> names = new ArrayList<>();
            List<CharSequence> ids = new ArrayList<>();
            for (TerminalAppearance.ColorScheme item : TerminalAppearance.getColorSchemes(context)) {
                if (!item.available) continue;
                names.add(context.getString(item.nameRes));
                ids.add(item.id);
            }
            scheme.setEntries(names.toArray(new CharSequence[0]));
            scheme.setEntryValues(ids.toArray(new CharSequence[0]));
            scheme.setValue(mChoices.colorSchemeId);
            scheme.setOnPreferenceChangeListener((preference, value) -> {
                mChoices.colorSchemeId = (String) value;
                apply();
                return true;
            });
        }

        ListPreference font = findPreference("appearance_font");
        if (font != null) {
            font.setEntries(new CharSequence[]{
                context.getString(R.string.font_jetbrains_mono),
                context.getString(R.string.font_system),
                context.getString(R.string.font_device)});
            font.setEntryValues(new CharSequence[]{
                TerminalAppearance.FONT_JETBRAINS_MONO,
                TerminalAppearance.FONT_SYSTEM,
                TerminalAppearance.FONT_DEVICE});
            font.setValue(mChoices.fontId);
            font.setOnPreferenceChangeListener((preference, value) -> {
                mChoices.fontId = (String) value;
                apply();
                return true;
            });
        }

        M3SliderPreference fontSize = findPreference("appearance_font_size");
        if (fontSize != null) {
            final float density = context.getResources().getDisplayMetrics().density;
            fontSize.setRange(8, 40);
            TermuxAppSharedPreferences termuxPreferences = TermuxAppSharedPreferences.build(context);
            if (termuxPreferences != null) fontSize.setValue(Math.max(8, Math.min(40, Math.round(termuxPreferences.getFontSize() / density))));
            fontSize.setOnPreferenceChangeListener((preference, value) -> {
                TermuxAppSharedPreferences target = TermuxAppSharedPreferences.build(context);
                if (target != null) target.setFontSize(Math.round(((Integer) value) * density));
                return true;
            });
        }

        ListPreference theme = findPreference("appearance_app_theme");
        if (theme != null) {
            theme.setEntries(new CharSequence[]{
                context.getString(R.string.app_theme_system),
                context.getString(R.string.app_theme_light),
                context.getString(R.string.app_theme_dark)});
            theme.setEntryValues(new CharSequence[]{AppTheme.SYSTEM, AppTheme.LIGHT, AppTheme.DARK});
            theme.setValue(AppTheme.get(context));
            theme.setOnPreferenceChangeListener((preference, value) -> {
                AppTheme.set(context.getApplicationContext(), (String) value);
                FragmentActivity host = getActivity();
                if (host instanceof androidx.appcompat.app.AppCompatActivity)
                    AppTheme.applyToActivity((androidx.appcompat.app.AppCompatActivity) host);
                return true;
            });
        }

        SwitchPreferenceCompat prompt = findPreference("appearance_prompt");
        if (prompt != null) {
            prompt.setChecked(mChoices.prompt);
            prompt.setOnPreferenceChangeListener((preference, value) -> {
                mChoices.prompt = (Boolean) value;
                apply();
                return true;
            });
        }

        SwitchPreferenceCompat greeting = findPreference("appearance_greeting");
        if (greeting != null) {
            greeting.setChecked(mChoices.greeting);
            greeting.setOnPreferenceChangeListener((preference, value) -> {
                mChoices.greeting = (Boolean) value;
                apply();
                return true;
            });
        }
    }

    @Override
    public void onDisplayPreferenceDialog(Preference preference) {
        if (!M3ListPreferenceDialog.show(this, preference)) super.onDisplayPreferenceDialog(preference);
    }

    private void apply() {
        final FragmentActivity activity = getActivity();
        if (activity == null) return;
        final TerminalAppearance.Choices choices = mChoices;
        mExecutor.execute(() -> {
            int message;
            try {
                TerminalAppearance.apply(activity, choices);
                message = R.string.appearance_applied;
            } catch (IOException e) {
                message = R.string.appearance_apply_failed;
            }
            final int toast = message;
            activity.runOnUiThread(() -> Toast.makeText(activity, toast, Toast.LENGTH_SHORT).show());
        });
    }

    @Override
    public void onDestroy() {
        mExecutor.shutdown();
        super.onDestroy();
    }

}
