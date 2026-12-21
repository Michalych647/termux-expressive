package com.termux.app.activities;

import android.content.Context;
import android.content.res.XmlResourceParser;
import android.os.Bundle;
import android.os.Environment;

import androidx.annotation.NonNull;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.CollapsingToolbarLayout;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.termux.R;
import com.termux.shared.activities.ReportActivity;
import com.termux.shared.file.FileUtils;
import com.termux.shared.models.ReportInfo;
import com.termux.app.models.UserAction;
import com.termux.shared.interact.ShareUtils;
import com.termux.shared.android.PackageUtils;
import com.termux.shared.termux.settings.preferences.TermuxAPIAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxFloatAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxTaskerAppSharedPreferences;
import com.termux.shared.termux.settings.preferences.TermuxWidgetAppSharedPreferences;
import com.termux.shared.android.AndroidUtils;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.TermuxUtils;
import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.theme.NightMode;

public class SettingsActivity extends AppCompatActivity implements PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {

    private static final String[][] SEARCH_PAGES = {
        {"termux_preferences", "com.termux.app.fragments.settings.TermuxPreferencesFragment"},
        {"termux_debugging_preferences", "com.termux.app.fragments.settings.termux.DebuggingPreferencesFragment"},
        {"termux_terminal_io_preferences", "com.termux.app.fragments.settings.termux.TerminalIOPreferencesFragment"},
        {"termux_terminal_view_preferences", "com.termux.app.fragments.settings.termux.TerminalViewPreferencesFragment"},
        {"backup_preferences", "com.termux.app.fragments.settings.BackupPreferencesFragment"},
        {"appearance_preferences", "com.termux.app.fragments.settings.TerminalAppearancePreferencesFragment"},
    };

    private static final class Entry {
        String title;
        String summary;
        String key;
        String pageFragment;
        String targetFragment;
        String searchText;
    }

    private CollapsingToolbarLayout mCollapsing;
    private EditText mSearchInput;
    private RecyclerView mResults;
    private View mSettingsContainer;
    private View mEmptyView;
    private CharSequence mRootTitle;
    private final List<Entry> mIndex = new ArrayList<>();
    private final Map<String, CharSequence> mPageTitles = new HashMap<>();
    private boolean mIndexBuilt;
    private final List<Entry> mShown = new ArrayList<>();
    private RecyclerView.Adapter<ResultHolder> mAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        com.termux.app.setup.AppTheme.applyToActivity(this);

        setContentView(R.layout.activity_settings);

        MaterialToolbar toolbar = findViewById(R.id.settings_toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        mRootTitle = getString(R.string.settings_title);
        mCollapsing = findViewById(R.id.settings_collapsing);
        mCollapsing.setTitle(mRootTitle);
        final int titleColor = com.google.android.material.color.MaterialColors.getColor(mCollapsing, com.google.android.material.R.attr.colorOnSurface);
        mCollapsing.setExpandedTitleColor(titleColor);
        mCollapsing.setCollapsedTitleTextColor(titleColor);
        mSettingsContainer = findViewById(R.id.settings);
        mEmptyView = findViewById(R.id.settings_search_empty);

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.settings, new RootPreferencesFragment())
                .commit();
        }

        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            FragmentManager fm = getSupportFragmentManager();
            int count = fm.getBackStackEntryCount();
            mCollapsing.setTitle(count == 0 ? mRootTitle : fm.getBackStackEntryAt(count - 1).getName());
        });

        mResults = findViewById(R.id.settings_search_results);
        mResults.setLayoutManager(new LinearLayoutManager(this));
        mAdapter = new RecyclerView.Adapter<ResultHolder>() {
            @Override
            public ResultHolder onCreateViewHolder(ViewGroup parent, int viewType) {
                return new ResultHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_settings_search_result, parent, false));
            }

            @Override
            public void onBindViewHolder(ResultHolder holder, int position) {
                Entry entry = mShown.get(position);
                holder.title.setText(entry.title);
                holder.summary.setText(entry.summary);
                holder.summary.setVisibility(TextUtils.isEmpty(entry.summary) ? View.GONE : View.VISIBLE);
                CharSequence page = mPageTitles.get(entry.pageFragment);
                holder.path.setText(page);
                holder.path.setVisibility(TextUtils.isEmpty(page) ? View.GONE : View.VISIBLE);
                holder.itemView.setOnClickListener(v -> openResult(entry));
            }

            @Override
            public int getItemCount() {
                return mShown.size();
            }
        };
        mResults.setAdapter(mAdapter);

        mSearchInput = findViewById(R.id.settings_search_input);
        final View searchClear = findViewById(R.id.settings_search_clear);
        searchClear.setOnClickListener(v -> mSearchInput.setText(""));
        mSearchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                searchClear.setVisibility(s == null || s.length() == 0 ? View.GONE : View.VISIBLE);
                runSearch(s == null ? "" : s.toString());
            }
        });
    }

    private static final class ResultHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView summary;
        final TextView path;

        ResultHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.result_title);
            summary = itemView.findViewById(R.id.result_summary);
            path = itemView.findViewById(R.id.result_path);
        }
    }

    private static final String APP_NS = "http://schemas.android.com/apk/res-auto";

    private void buildIndex() {
        if (mIndexBuilt) return;
        mIndexBuilt = true;
        parsePreferencesXml(R.xml.root_preferences, "");
        for (String[] page : SEARCH_PAGES) {
            int xml = getResources().getIdentifier(page[0], "xml", getPackageName());
            if (xml == 0) continue;
            parsePreferencesXml(xml, page[1]);
        }
    }

    private String readAttribute(XmlResourceParser parser, String name) {
        int resId = parser.getAttributeResourceValue(APP_NS, name, 0);
        if (resId != 0) {
            try {
                return getString(resId);
            } catch (Exception ignored) {
                return null;
            }
        }
        return parser.getAttributeValue(APP_NS, name);
    }

    private void parsePreferencesXml(int xml, String pageFragment) {
        try (XmlResourceParser parser = getResources().getXml(xml)) {
            int event = parser.getEventType();
            while (event != XmlResourceParser.END_DOCUMENT) {
                if (event == XmlResourceParser.START_TAG && !parser.getName().equals("PreferenceScreen")) {
                    String title = readAttribute(parser, "title");
                    String fragment = readAttribute(parser, "fragment");
                    if (!TextUtils.isEmpty(title) && fragment != null)
                        mPageTitles.put(fragment, title);
                    if (pageFragment != null && !TextUtils.isEmpty(title) && (!pageFragment.isEmpty() || fragment != null)) {
                        Entry entry = new Entry();
                        entry.title = title;
                        entry.summary = readAttribute(parser, "summary");
                        entry.key = readAttribute(parser, "key");
                        entry.pageFragment = pageFragment;
                        entry.targetFragment = fragment;
                        entry.searchText = (title + " " + (entry.summary == null ? "" : entry.summary)).toLowerCase(Locale.getDefault());
                        mIndex.add(entry);
                    }
                }
                event = parser.next();
            }
        } catch (Exception ignored) {
        }
    }

    private void runSearch(String query) {
        String trimmed = query.trim().toLowerCase(Locale.getDefault());
        mShown.clear();
        if (trimmed.isEmpty()) {
            mResults.setVisibility(View.GONE);
            mEmptyView.setVisibility(View.GONE);
            mSettingsContainer.setVisibility(View.VISIBLE);
            mAdapter.notifyDataSetChanged();
            return;
        }
        buildIndex();
        for (Entry entry : mIndex) {
            if (entry.searchText.contains(trimmed)) mShown.add(entry);
        }
        mSettingsContainer.setVisibility(View.GONE);
        mResults.setVisibility(mShown.isEmpty() ? View.GONE : View.VISIBLE);
        mEmptyView.setVisibility(mShown.isEmpty() ? View.VISIBLE : View.GONE);
        mAdapter.notifyDataSetChanged();
    }

    private void openResult(Entry entry) {
        if (entry.targetFragment != null) {
            openFragment(entry.targetFragment, mPageTitles.containsKey(entry.targetFragment) ? mPageTitles.get(entry.targetFragment) : entry.title, null);
        } else {
            CharSequence title = mPageTitles.containsKey(entry.pageFragment) ? mPageTitles.get(entry.pageFragment) : entry.title;
            openFragment(entry.pageFragment, title, entry.key);
        }
    }

    private void openFragment(String className, CharSequence title, String highlightKey) {
        mSearchInput.setText("");
        FragmentManager fm = getSupportFragmentManager();
        Fragment fragment = fm.getFragmentFactory().instantiate(getClassLoader(), className);
        fm.beginTransaction()
            .setReorderingAllowed(true)
            .replace(R.id.settings, fragment)
            .addToBackStack(String.valueOf(title))
            .commit();
        if (highlightKey != null && fragment instanceof PreferenceFragmentCompat) {
            getWindow().getDecorView().postDelayed(() -> {
                if (fragment.isAdded()) ((PreferenceFragmentCompat) fragment).scrollToPreference(highlightKey);
            }, 300);
        }
    }

    @Override
    public boolean onPreferenceStartFragment(PreferenceFragmentCompat caller, Preference pref) {
        openFragment(pref.getFragment(), pref.getTitle(), null);
        return true;
    }

    @Override
    public void onBackPressed() {
        if (mSearchInput != null && mSearchInput.length() > 0) {
            mSearchInput.setText("");
            return;
        }
        super.onBackPressed();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    public static class RootPreferencesFragment extends com.termux.app.fragments.settings.M3PreferenceFragment {
        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context context = getContext();
            if (context == null) return;

            setPreferencesFromResource(R.xml.root_preferences, rootKey);
            configureLanguagePreference(context);
            Preference mirrors = findPreference("mirrors");
            if (mirrors != null) mirrors.setOnPreferenceClickListener(preference -> {
                startActivity(new android.content.Intent(context, com.termux.app.mirror.MirrorActivity.class));
                return true;
            });

            new Thread() {
                @Override
                public void run() {
                    configureTermuxAPIPreference(context);
                    configureTermuxFloatPreference(context);
                    configureTermuxTaskerPreference(context);
                    configureTermuxWidgetPreference(context);
                    configureAboutPreference(context);
                    configureDonatePreference(context);
                }
            }.start();
        }

        @Override
        public void onDisplayPreferenceDialog(Preference preference) {
            if (!com.termux.app.ui.M3ListPreferenceDialog.show(this, preference)) super.onDisplayPreferenceDialog(preference);
        }

        private void configureLanguagePreference(@NonNull Context context) {
            androidx.preference.ListPreference language = findPreference("app_language");
            if (language == null) return;
            language.setEntries(new CharSequence[]{"English", "Русский"});
            language.setEntryValues(new CharSequence[]{com.termux.app.setup.AppLanguage.ENGLISH, com.termux.app.setup.AppLanguage.RUSSIAN});
            language.setValue(com.termux.app.setup.AppLanguage.get(context));
            language.setOnPreferenceChangeListener((preference, value) -> {
                final Context appContext = context.getApplicationContext();
                com.termux.app.setup.AppLanguage.set(appContext, (String) value);
                new Thread(() -> {
                    try {
                        if (com.termux.app.setup.TerminalAppearance.isBootstrapInstalled())
                            com.termux.app.setup.TerminalAppearance.apply(appContext, com.termux.app.setup.TerminalAppearance.loadChoices(appContext));
                    } catch (java.io.IOException ignored) {
                    }
                }).start();
                return true;
            });
        }

        private void configureTermuxAPIPreference(@NonNull Context context) {
            Preference termuxAPIPreference = findPreference("termux_api");
            if (termuxAPIPreference != null) {
                TermuxAPIAppSharedPreferences preferences = TermuxAPIAppSharedPreferences.build(context, false);
                // If failed to get app preferences, then likely app is not installed, so do not show its preference
                termuxAPIPreference.setVisible(preferences != null);
            }
        }

        private void configureTermuxFloatPreference(@NonNull Context context) {
            Preference termuxFloatPreference = findPreference("termux_float");
            if (termuxFloatPreference != null) {
                TermuxFloatAppSharedPreferences preferences = TermuxFloatAppSharedPreferences.build(context, false);
                // If failed to get app preferences, then likely app is not installed, so do not show its preference
                termuxFloatPreference.setVisible(preferences != null);
            }
        }

        private void configureTermuxTaskerPreference(@NonNull Context context) {
            Preference termuxTaskerPreference = findPreference("termux_tasker");
            if (termuxTaskerPreference != null) {
                TermuxTaskerAppSharedPreferences preferences = TermuxTaskerAppSharedPreferences.build(context, false);
                // If failed to get app preferences, then likely app is not installed, so do not show its preference
                termuxTaskerPreference.setVisible(preferences != null);
            }
        }

        private void configureTermuxWidgetPreference(@NonNull Context context) {
            Preference termuxWidgetPreference = findPreference("termux_widget");
            if (termuxWidgetPreference != null) {
                TermuxWidgetAppSharedPreferences preferences = TermuxWidgetAppSharedPreferences.build(context, false);
                // If failed to get app preferences, then likely app is not installed, so do not show its preference
                termuxWidgetPreference.setVisible(preferences != null);
            }
        }

        private void configureAboutPreference(@NonNull Context context) {
            Preference aboutPreference = findPreference("about");
            if (aboutPreference != null) {
                aboutPreference.setOnPreferenceClickListener(preference -> {
                    new Thread() {
                        @Override
                        public void run() {
                            String title = "About";

                            StringBuilder aboutString = new StringBuilder();
                            aboutString.append(TermuxUtils.getAppInfoMarkdownString(context, TermuxUtils.AppInfoMode.TERMUX_AND_PLUGIN_PACKAGES));
                            aboutString.append("\n\n").append(AndroidUtils.getDeviceInfoMarkdownString(context, true));
                            aboutString.append("\n\n").append(TermuxUtils.getImportantLinksMarkdownString(context));

                            String userActionName = UserAction.ABOUT.getName();

                            ReportInfo reportInfo = new ReportInfo(userActionName,
                                TermuxConstants.TERMUX_APP.TERMUX_SETTINGS_ACTIVITY_NAME, title);
                            reportInfo.setReportString(aboutString.toString());
                            reportInfo.setReportSaveFileLabelAndPath(userActionName,
                                Environment.getExternalStorageDirectory() + "/" +
                                    FileUtils.sanitizeFileName(TermuxConstants.TERMUX_APP_NAME + "-" + userActionName + ".log", true, true));

                            ReportActivity.startReportActivity(context, reportInfo);
                        }
                    }.start();

                    return true;
                });
            }
        }

        private void configureDonatePreference(@NonNull Context context) {
            Preference donatePreference = findPreference("donate");
            if (donatePreference != null) {
                String signingCertificateSHA256Digest = PackageUtils.getSigningCertificateSHA256DigestForPackage(context);
                if (signingCertificateSHA256Digest != null) {
                    // If APK is a Google Playstore release, then do not show the donation link
                    // since Termux isn't exempted from the playstore policy donation links restriction
                    // Check Fund solicitations: https://pay.google.com/intl/en_in/about/policy/
                    String apkRelease = TermuxUtils.getAPKRelease(signingCertificateSHA256Digest);
                    if (apkRelease == null || apkRelease.equals(TermuxConstants.APK_RELEASE_GOOGLE_PLAYSTORE_SIGNING_CERTIFICATE_SHA256_DIGEST)) {
                        donatePreference.setVisible(false);
                        return;
                    } else {
                        donatePreference.setVisible(true);
                    }
                }

                donatePreference.setOnPreferenceClickListener(preference -> {
                    ShareUtils.openUrl(context, TermuxConstants.TERMUX_DONATE_URL);
                    return true;
                });
            }
        }
    }

}
