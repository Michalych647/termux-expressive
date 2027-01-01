package com.termux.app.packages;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.widget.TextViewCompat;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.ui.ActionsSheet;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.shell.command.environment.TermuxShellEnvironment;
import com.termux.shared.view.KeyboardUtils;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class PackagesPanel {

    private static final String APT = "apt-get -y -o APT::Status-Fd=1 -o Dpkg::Options::=--force-confdef -o Dpkg::Options::=--force-confold ";

    private static boolean sBusy;
    private static int sPercent;
    private static String sStatus = "";
    private static WeakReference<PackagesPanel> sPanel = new WeakReference<>(null);

    private final TermuxActivity mActivity;
    private final EditText mSearch;
    private final LinearProgressIndicator mProgress;
    private final TextView mStatus;
    private final View mUpdateAll;
    private final List<String[]> mAll = new ArrayList<>();
    private final List<String[]> mShown = new ArrayList<>();
    private final ArrayAdapter<String[]> mAdapter;

    public PackagesPanel(TermuxActivity activity, View root) {
        mActivity = activity;
        mSearch = root.findViewById(R.id.packages_search);
        mProgress = root.findViewById(R.id.packages_progress);
        mStatus = root.findViewById(R.id.packages_status);
        mUpdateAll = root.findViewById(R.id.packages_update_all);
        mAdapter = new ArrayAdapter<String[]>(activity, 0, mShown) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView row = (TextView) convertView;
                if (row == null) {
                    row = new TextView(mActivity);
                    int padding = Math.round(12 * mActivity.getResources().getDisplayMetrics().density);
                    row.setPadding(padding, padding * 2 / 3, padding, padding * 2 / 3);
                    TextViewCompat.setTextAppearance(row, com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
                    row.setTextColor(MaterialColors.getColor(mStatus, com.google.android.material.R.attr.colorOnSurface));
                }
                String[] item = mShown.get(position);
                row.setText(item[0] + "\n" + item[1]);
                return row;
            }
        };
        ListView list = root.findViewById(R.id.packages_list);
        list.setAdapter(mAdapter);
        list.setOnItemClickListener((parent, view, position, id) -> showActions(mShown.get(position)[0]));
        mUpdateAll.setOnClickListener(v -> run("pkg update -y && " + APT + "dist-upgrade", null));
        mSearch.setOnClickListener(v -> v.postDelayed(() -> KeyboardUtils.showSoftKeyboard(mActivity, v), 100));
        mSearch.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) v.postDelayed(() -> KeyboardUtils.showSoftKeyboard(mActivity, v), 300);
        });
        mSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                filter();
            }
        });
        sPanel = new WeakReference<>(this);
        render();
    }

    public void refresh() {
        new Thread(() -> {
            final List<String[]> packages = installed();
            mActivity.runOnUiThread(() -> {
                mAll.clear();
                mAll.addAll(packages);
                filter();
            });
        }).start();
    }

    private static List<String[]> installed() {
        List<String[]> packages = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(TermuxConstants.TERMUX_PREFIX_DIR_PATH + "/var/lib/dpkg/status"))) {
            String line;
            String name = null;
            String version = "";
            boolean installed = false;
            do {
                line = reader.readLine();
                if (line == null || line.isEmpty()) {
                    if (name != null && installed) packages.add(new String[]{name, version});
                    name = null;
                    version = "";
                    installed = false;
                } else if (line.startsWith("Package: ")) {
                    name = line.substring(9).trim();
                } else if (line.startsWith("Version: ")) {
                    version = line.substring(9).trim();
                } else if (line.startsWith("Status: ")) {
                    installed = line.endsWith(" installed");
                }
            } while (line != null);
        } catch (IOException ignored) {
        }
        Collections.sort(packages, (a, b) -> a[0].compareTo(b[0]));
        return packages;
    }

    private void filter() {
        String query = mSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        mShown.clear();
        for (String[] item : mAll) if (item[0].contains(query)) mShown.add(item);
        mAdapter.notifyDataSetChanged();
    }

    private void showActions(String name) {
        if (sBusy) return;
        Menu menu = new androidx.appcompat.widget.PopupMenu(mActivity, mStatus).getMenu();
        menu.add(Menu.NONE, 1, Menu.NONE, R.string.packages_update)
            .setIcon(AppCompatResources.getDrawable(mActivity, R.drawable.ic_update));
        menu.add(Menu.NONE, 2, Menu.NONE, R.string.packages_remove)
            .setIcon(AppCompatResources.getDrawable(mActivity, R.drawable.ic_delete));
        ActionsSheet.show(mActivity, name, menu, item -> {
            if (item.getItemId() == 1) run("pkg update -y && " + APT + "install --only-upgrade \"$1\"", name);
            else confirmRemove(name);
            return true;
        }, null);
    }

    private void confirmRemove(String name) {
        final Context context = mActivity.getApplicationContext();
        new Thread(() -> {
            final StringBuilder removed = new StringBuilder();
            final boolean possible = execute(context, "apt-get -s remove \"$1\"", name, line -> {
                if (line.startsWith("Remv ")) removed.append(line.split(" ")[1]).append('\n');
            });
            mActivity.runOnUiThread(() -> {
                if (mActivity.isFinishing() || mActivity.isDestroyed()) return;
                if (!possible || removed.length() == 0) {
                    mActivity.showToast(mActivity.getString(R.string.packages_failed, name), true);
                    return;
                }
                new MaterialAlertDialogBuilder(mActivity)
                    .setMessage(mActivity.getString(R.string.packages_remove_confirm, removed.toString().trim()))
                    .setPositiveButton(R.string.packages_remove, (dialog, which) -> run(APT + "remove \"$1\"", name))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
            });
        }).start();
    }

    private interface LineListener {
        void onLine(String line);
    }

    private static boolean execute(Context context, String script, String argument, LineListener listener) {
        try {
            ProcessBuilder builder = new ProcessBuilder(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/bash", "-c",
                script, "packages", argument == null ? "" : argument);
            Map<String, String> environment = builder.environment();
            environment.clear();
            for (Map.Entry<String, String> entry : new TermuxShellEnvironment().getEnvironment(context, false).entrySet()) {
                if (entry.getValue() != null) environment.put(entry.getKey(), entry.getValue());
            }
            environment.put("DEBIAN_FRONTEND", "noninteractive");
            builder.redirectErrorStream(true);
            Process process = builder.start();
            process.getOutputStream().close();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) listener.onLine(line);
            }
            return process.waitFor() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void run(String script, String argument) {
        if (sBusy) return;
        sBusy = true;
        sPercent = 0;
        sStatus = "";
        render();
        final Context context = mActivity.getApplicationContext();
        final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        new Thread(() -> {
            final String[] last = {""};
            final boolean success = execute(context, script, argument, line -> {
                String[] fields = line.split(":", 4);
                if (fields.length == 4 && (fields[0].equals("dlstatus") || fields[0].equals("pmstatus"))) {
                    try {
                        float value = Float.parseFloat(fields[2]);
                        int percent = fields[0].equals("dlstatus") ? 10 + (int) (value * 0.4f) : 50 + (int) (value * 0.5f);
                        handler.post(() -> update(percent, fields[3]));
                    } catch (NumberFormatException ignored) {
                    }
                } else if (!line.trim().isEmpty()) {
                    last[0] = line.trim();
                    handler.post(() -> update(0, line.trim()));
                }
            });
            handler.post(() -> {
                sBusy = false;
                sPercent = success ? 100 : sPercent;
                sStatus = success ? context.getString(R.string.packages_done) : context.getString(R.string.packages_failed, last[0]);
                PackagesPanel panel = sPanel.get();
                if (panel != null) {
                    panel.render();
                    panel.refresh();
                }
            });
        }).start();
    }

    private static void update(int percent, String status) {
        sPercent = Math.max(sPercent, Math.min(percent, 100));
        sStatus = status;
        PackagesPanel panel = sPanel.get();
        if (panel != null) panel.render();
    }

    private void render() {
        boolean visible = sBusy || !sStatus.isEmpty();
        mProgress.setVisibility(visible ? View.VISIBLE : View.GONE);
        mProgress.setProgressCompat(sPercent, true);
        mStatus.setVisibility(visible ? View.VISIBLE : View.GONE);
        mStatus.setText(sBusy ? sPercent + "%  " + sStatus : sStatus);
        mUpdateAll.setEnabled(!sBusy);
    }
}
