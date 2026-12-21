package com.termux.app.mirror;

import android.os.Bundle;
import android.system.Os;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.termux.R;
import com.termux.shared.termux.TermuxConstants;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MirrorActivity extends AppCompatActivity {

    private static final File MIRRORS_DIR = new File(TermuxConstants.TERMUX_PREFIX_DIR_PATH, "etc/termux/mirrors");
    private static final File CHOSEN = new File(TermuxConstants.TERMUX_PREFIX_DIR_PATH, "etc/termux/chosen_mirrors");
    private static final Pattern URL = Pattern.compile("https?://\\S+");
    private static final Pattern VARIABLE = Pattern.compile("^\\s*(MAIN|ROOT|X11)\\s*=\\s*\"?([^\"\\s]*)\"?");

    private static final class Item {
        String name;
        String group;
        File file;
        boolean isGroup;
        String search;
    }

    private final List<Item> mAll = new ArrayList<>();
    private final List<Item> mShown = new ArrayList<>();
    private RecyclerView.Adapter<Holder> mAdapter;
    private TextView mEmpty;
    private String mCurrent = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.termux.app.setup.AppTheme.applyToActivity(this);
        setContentView(R.layout.activity_mirrors);

        MaterialToolbar toolbar = findViewById(R.id.mirrors_toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationOnClickListener(v -> finish());

        mEmpty = findViewById(R.id.mirrors_empty);
        RecyclerView list = findViewById(R.id.mirrors_list);
        list.setLayoutManager(new LinearLayoutManager(this));
        mAdapter = new RecyclerView.Adapter<Holder>() {
            @NonNull
            @Override
            public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_mirror, parent, false));
            }

            @Override
            public void onBindViewHolder(@NonNull Holder holder, int position) {
                final Item item = mShown.get(position);
                holder.title.setText(item.name);
                holder.subtitle.setText(item.isGroup ? getString(R.string.mirrors_group)
                    : item.group != null ? item.group : getString(R.string.mirrors_single));
                holder.check.setVisibility(isCurrent(item) ? View.VISIBLE : View.GONE);
                holder.row.setOnClickListener(v -> confirm(item));
            }

            @Override
            public int getItemCount() {
                return mShown.size();
            }
        };
        list.setAdapter(mAdapter);

        EditText search = findViewById(R.id.mirrors_search_input);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                filter(s.toString());
            }
        });

        load();
        filter("");
    }

    private static final class Holder extends RecyclerView.ViewHolder {
        final View row;
        final TextView title;
        final TextView subtitle;
        final View check;

        Holder(View view) {
            super(view);
            row = view.findViewById(R.id.mirror_row);
            title = view.findViewById(R.id.mirror_title);
            subtitle = view.findViewById(R.id.mirror_subtitle);
            check = view.findViewById(R.id.mirror_check);
        }
    }

    private void load() {
        mAll.clear();
        try {
            mCurrent = CHOSEN.exists() ? CHOSEN.getCanonicalPath() : "";
        } catch (IOException e) {
            mCurrent = "";
        }
        File[] entries = MIRRORS_DIR.listFiles();
        if (entries == null) return;
        Arrays.sort(entries, (a, b) -> {
            if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? 1 : -1;
            return a.getName().compareToIgnoreCase(b.getName());
        });
        for (File entry : entries) {
            if (entry.isDirectory()) {
                mAll.add(create(entry.getName(), null, entry, true));
                File[] children = entry.listFiles();
                if (children == null) continue;
                Arrays.sort(children, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                for (File child : children) {
                    if (child.isFile()) mAll.add(create(child.getName(), entry.getName(), child, false));
                }
            } else {
                mAll.add(create(entry.getName(), null, entry, false));
            }
        }
    }

    private Item create(String name, String group, File file, boolean isGroup) {
        Item item = new Item();
        item.name = name;
        item.group = group;
        item.file = file;
        item.isGroup = isGroup;
        item.search = (name + " " + (group == null ? "" : group)).toLowerCase(Locale.ROOT);
        return item;
    }

    private boolean isCurrent(Item item) {
        try {
            return !mCurrent.isEmpty() && item.file.getCanonicalPath().equals(mCurrent);
        } catch (IOException e) {
            return false;
        }
    }

    private void filter(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        mShown.clear();
        for (Item item : mAll) {
            if (q.isEmpty() || item.search.contains(q)) mShown.add(item);
        }
        mAdapter.notifyDataSetChanged();
        mEmpty.setVisibility(mShown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirm(Item item) {
        new MaterialAlertDialogBuilder(this)
            .setTitle(R.string.mirrors_title)
            .setMessage(getString(R.string.mirrors_confirm, item.name))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, (d, w) -> apply(item))
            .show();
    }

    private void apply(Item item) {
        final EditText search = findViewById(R.id.mirrors_search_input);
        new Thread(() -> {
            boolean ok;
            try {
                applyMirror(item);
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            final boolean success = ok;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                Toast.makeText(this, success ? R.string.mirrors_applied : R.string.mirrors_failed, Toast.LENGTH_LONG).show();
                load();
                filter(search.getText().toString());
            });
        }).start();
    }

    private static void applyMirror(Item item) throws Exception {
        File source = item.file;
        if (item.isGroup) {
            File[] children = item.file.listFiles();
            if (children == null || children.length == 0) throw new IOException("empty group");
            Arrays.sort(children);
            source = children[0];
        }
        Map<String, String> variables = parse(source);
        if (variables.get("MAIN") == null) throw new IOException("no MAIN");

        CHOSEN.delete();
        Os.symlink(item.file.getAbsolutePath(), CHOSEN.getAbsolutePath());

        File apt = new File(TermuxConstants.TERMUX_PREFIX_DIR_PATH, "etc/apt");
        replaceUrl(new File(apt, "sources.list"), variables.get("MAIN"));
        replaceUrl(new File(apt, "sources.list.d/root.list"), variables.get("ROOT"));
        replaceUrl(new File(apt, "sources.list.d/x11.list"), variables.get("X11"));
    }

    private static Map<String, String> parse(File file) throws IOException {
        Map<String, String> variables = new HashMap<>();
        for (String line : new String(readAll(file), StandardCharsets.UTF_8).split("\n")) {
            Matcher matcher = VARIABLE.matcher(line);
            if (matcher.find()) variables.put(matcher.group(1), matcher.group(2));
        }
        return variables;
    }

    private static void replaceUrl(File file, String url) throws IOException {
        if (url == null || url.isEmpty() || !file.isFile()) return;
        String text = new String(readAll(file), StandardCharsets.UTF_8);
        Matcher matcher = URL.matcher(text);
        if (!matcher.find()) return;
        String result = text.substring(0, matcher.start()) + url + text.substring(matcher.end());
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(result.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static byte[] readAll(File file) throws IOException {
        try (FileInputStream in = new FileInputStream(file); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            return out.toByteArray();
        }
    }
}
