package com.termux.app.files;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.widget.ImageViewCompat;
import androidx.core.widget.TextViewCompat;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.ui.ActionsSheet;
import com.termux.app.ui.TextInputDialog;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.view.KeyboardUtils;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class FilesPanel {

    private static final String EXTERNAL = "/storage/emulated/0";
    private static final int SEARCH_LIMIT = 300;
    private static final int SEARCH_VISITS = 50000;

    private static final int CD = 1;
    private static final int OPEN = 2;
    private static final int RUN = 3;
    private static final int RENAME = 4;
    private static final int MOVE = 5;
    private static final int COPY = 6;
    private static final int DELETE = 7;
    private static final int NEW_FILE = 8;

    private static final class Node {
        final File file;
        final int depth;
        final String label;
        final boolean directory;

        Node(File file, int depth, String label) {
            this.file = file;
            this.depth = depth;
            this.label = label;
            this.directory = file.isDirectory();
        }
    }

    private final TermuxActivity mActivity;
    private final LinearLayout mPath;
    private final HorizontalScrollView mPathScroll;
    private final EditText mSearch;
    private final View mBack;
    private final List<Node> mNodes = new ArrayList<>();
    private final Set<String> mExpanded = new HashSet<>();
    private final ArrayDeque<String> mHistory = new ArrayDeque<>();
    private String mCurrent = "";
    private volatile int mSearchGeneration;

    private final BaseAdapter mAdapter = new BaseAdapter() {
        @Override
        public int getCount() {
            return mNodes.size();
        }

        @Override
        public Object getItem(int position) {
            return mNodes.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            return bind(mNodes.get(position), convertView);
        }
    };

    public FilesPanel(TermuxActivity activity, View root) {
        mActivity = activity;
        mPath = root.findViewById(R.id.files_path);
        mPathScroll = root.findViewById(R.id.files_path_scroll);
        mSearch = root.findViewById(R.id.files_search);
        mBack = root.findViewById(R.id.files_back);
        ListView list = root.findViewById(R.id.files_list);
        list.setAdapter(mAdapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            Node node = mNodes.get(position);
            if (node.directory) navigate(node.file.getAbsolutePath());
            else ScriptRunner.open(mActivity, node.file);
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            showActions(mNodes.get(position));
            return true;
        });
        mBack.setOnClickListener(v -> {
            if (!mHistory.isEmpty()) show(mHistory.pop());
        });
        root.findViewById(R.id.files_home).setOnClickListener(v -> navigate(""));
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
                refresh();
            }
        });
        show("");
    }

    private void navigate(String path) {
        if (!allowed(path)) {
            mActivity.showToast(mActivity.getString(R.string.files_no_root), false);
            return;
        }
        if (!path.equals(mCurrent)) mHistory.push(mCurrent);
        show(path);
    }

    private static boolean allowed(String path) {
        if (path.isEmpty() || inside(path, EXTERNAL) || inside(path, TermuxConstants.TERMUX_FILES_DIR_PATH)) return true;
        String search = System.getenv("PATH") + ":/system/bin:/system/xbin:/sbin:/su/bin:/debug_ramdisk";
        for (String directory : search.split(":")) {
            if (!directory.startsWith(TermuxConstants.TERMUX_FILES_DIR_PATH) && new File(directory, "su").exists()) return true;
        }
        return false;
    }

    private static boolean inside(String path, String root) {
        return path.equals(root) || path.startsWith(root + "/");
    }

    private void show(String path) {
        mCurrent = path;
        mBack.setEnabled(!mHistory.isEmpty());
        mBack.setAlpha(mHistory.isEmpty() ? 0.38f : 1f);
        buildPath();
        if (mSearch.length() > 0) mSearch.setText("");
        else refresh();
    }

    private List<Node> roots() {
        List<Node> roots = new ArrayList<>();
        roots.add(new Node(new File(TermuxConstants.TERMUX_FILES_DIR_PATH), 0, "Termux"));
        if (new File(TermuxConstants.TERMUX_STORAGE_HOME_DIR_PATH).isDirectory())
            roots.add(new Node(new File(EXTERNAL), 0, mActivity.getString(R.string.files_external)));
        return roots;
    }

    public void refresh() {
        final int generation = ++mSearchGeneration;
        final String query = mSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            mNodes.clear();
            if (mCurrent.isEmpty()) {
                for (Node node : roots()) {
                    mNodes.add(node);
                    addChildren(node, 1);
                }
            } else {
                addChildren(new Node(new File(mCurrent), -1, ""), 0);
            }
            mAdapter.notifyDataSetChanged();
            return;
        }
        final List<File> start = new ArrayList<>();
        if (mCurrent.isEmpty()) for (Node node : roots()) start.add(node.file);
        else start.add(new File(mCurrent));
        new Thread(() -> {
            final List<Node> found = search(start, query, generation);
            mActivity.runOnUiThread(() -> {
                if (generation != mSearchGeneration) return;
                mNodes.clear();
                mNodes.addAll(found);
                mAdapter.notifyDataSetChanged();
            });
        }).start();
    }

    private List<Node> search(List<File> start, String query, int generation) {
        List<Node> found = new ArrayList<>();
        ArrayDeque<File> queue = new ArrayDeque<>(start);
        int visits = 0;
        while (!queue.isEmpty() && generation == mSearchGeneration && visits < SEARCH_VISITS && found.size() < SEARCH_LIMIT) {
            File[] children = queue.poll().listFiles();
            if (children == null) continue;
            for (File child : children) {
                visits++;
                if (child.getName().toLowerCase(Locale.ROOT).contains(query) && found.size() < SEARCH_LIMIT)
                    found.add(new Node(child, 0, child.getName() + "\n" + child.getParent()));
                if (child.isDirectory() && !FileOps.isLink(child)) queue.add(child);
            }
        }
        return found;
    }

    private void addChildren(Node node, int depth) {
        if (node.depth >= 0 && !mExpanded.contains(node.file.getAbsolutePath())) return;
        File[] children = node.file.listFiles();
        if (children == null) return;
        Arrays.sort(children, (a, b) -> a.isDirectory() != b.isDirectory()
            ? (a.isDirectory() ? -1 : 1) : a.getName().compareToIgnoreCase(b.getName()));
        for (File child : children) {
            Node next = new Node(child, depth, child.getName());
            mNodes.add(next);
            if (next.directory) addChildren(next, depth + 1);
        }
    }

    private void buildPath() {
        mPath.removeAllViews();
        if (mCurrent.isEmpty()) return;
        String files = TermuxConstants.TERMUX_FILES_DIR_PATH;
        String base = "";
        if (mCurrent.equals(files) || mCurrent.startsWith(files + "/")) {
            base = files;
            addSegment("Termux", files);
        } else {
            addSegment("/", "/");
        }
        StringBuilder path = new StringBuilder(base);
        for (String part : mCurrent.substring(base.length()).split("/")) {
            if (part.isEmpty()) continue;
            path.append('/').append(part);
            addSegment(part, path.toString());
        }
        mPathScroll.post(() -> mPathScroll.fullScroll(View.FOCUS_RIGHT));
    }

    private void addSegment(String label, String path) {
        if (mPath.getChildCount() > 0) {
            ImageView separator = new ImageView(mActivity);
            separator.setImageResource(R.drawable.ic_chevron_right);
            tint(separator);
            mPath.addView(separator, new LinearLayout.LayoutParams(dp(16), dp(16)));
        }
        TextView segment = new TextView(mActivity);
        segment.setText(label);
        TextViewCompat.setTextAppearance(segment, com.google.android.material.R.style.TextAppearance_Material3_LabelLarge);
        segment.setGravity(Gravity.CENTER);
        segment.setMinWidth(dp(32));
        segment.setPadding(dp(6), 0, dp(6), 0);
        segment.setOnClickListener(v -> navigate(path));
        mPath.addView(segment, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
    }

    private View bind(Node node, View convertView) {
        LinearLayout row = (LinearLayout) convertView;
        if (row == null) {
            Context context = mActivity;
            row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(48));
            ImageView chevron = new ImageView(context);
            chevron.setPadding(dp(4), dp(12), dp(4), dp(12));
            tint(chevron);
            row.addView(chevron, new LinearLayout.LayoutParams(dp(32), dp(48)));
            TextView name = new TextView(context);
            TextViewCompat.setTextAppearance(name, com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            name.setTextColor(MaterialColors.getColor(mPath, com.google.android.material.R.attr.colorOnSurface));
            name.setCompoundDrawablePadding(dp(12));
            name.setMaxLines(3);
            name.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        row.setPadding(dp(12) * Math.min(node.depth, 8), 0, 0, 0);
        ImageView chevron = (ImageView) row.getChildAt(0);
        boolean tree = node.directory && mSearch.length() == 0;
        String path = node.file.getAbsolutePath();
        chevron.setVisibility(tree ? View.VISIBLE : View.INVISIBLE);
        chevron.setImageResource(mExpanded.contains(path) ? R.drawable.ic_expand_more : R.drawable.ic_chevron_right);
        chevron.setOnClickListener(tree ? v -> {
            if (!mExpanded.remove(path)) mExpanded.add(path);
            refresh();
        } : null);
        chevron.setClickable(tree);
        TextView name = (TextView) row.getChildAt(1);
        name.setText(node.label);
        Drawable icon = AppCompatResources.getDrawable(mActivity, node.directory ? R.drawable.ic_folder : R.drawable.ic_file);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(MaterialColors.getColor(mPath, node.directory
                ? androidx.appcompat.R.attr.colorPrimary : com.google.android.material.R.attr.colorOnSurfaceVariant));
        }
        name.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
        return row;
    }

    private void showActions(Node node) {
        File file = node.file;
        String path = file.getAbsolutePath();
        boolean root = path.equals(TermuxConstants.TERMUX_FILES_DIR_PATH) || path.equals(EXTERNAL)
            || path.equals(TermuxConstants.TERMUX_PREFIX_DIR_PATH) || path.equals(TermuxConstants.TERMUX_HOME_DIR_PATH);
        Menu menu = new androidx.appcompat.widget.PopupMenu(mActivity, mPath).getMenu();
        if (node.directory) {
            add(menu, CD, R.string.files_cd, R.drawable.ic_terminal);
            add(menu, NEW_FILE, R.string.files_new_file, R.drawable.ic_file);
        } else {
            add(menu, OPEN, R.string.files_open, R.drawable.ic_edit);
            if (ScriptRunner.canRun(file)) add(menu, RUN, R.string.files_run, R.drawable.ic_play);
        }
        if (!root) {
            add(menu, RENAME, R.string.files_rename, R.drawable.ic_edit);
            add(menu, MOVE, R.string.files_move, R.drawable.ic_move);
            add(menu, COPY, R.string.files_copy, R.drawable.ic_copy);
            add(menu, DELETE, R.string.files_delete, R.drawable.ic_delete);
        }
        ActionsSheet.show(mActivity, file.getName(), menu, item -> {
            onAction(item.getItemId(), file);
            return true;
        }, null, item -> {
            if (item.getItemId() == CD) copyPath(file);
            else if (item.getItemId() == OPEN) openExternally(file);
            else return false;
            return true;
        });
    }

    private void copyPath(File file) {
        android.content.ClipboardManager clipboard = (android.content.ClipboardManager) mActivity.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("path", file.getAbsolutePath()));
        mActivity.showToast(mActivity.getString(R.string.msg_copied), false);
    }

    private void openExternally(File file) {
        String name = file.getName();
        String type = android.webkit.MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT));
        android.content.Intent view = new android.content.Intent(android.content.Intent.ACTION_VIEW)
            .setDataAndType(com.termux.shared.net.uri.UriUtils.getContentUri(TermuxConstants.TERMUX_FILE_SHARE_URI_AUTHORITY, file.getAbsolutePath()),
                type == null ? "*/*" : type)
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            com.termux.app.TermuxOpenReceiver.ContentProvider.SHARED_BY_USER.add(file.getCanonicalPath());
            mActivity.startActivity(android.content.Intent.createChooser(view, name));
        } catch (IOException | android.content.ActivityNotFoundException e) {
            mActivity.showToast(mActivity.getString(R.string.files_failed), true);
        }
    }

    private void createFile(File directory) {
        TextInputDialog.show(mActivity, mActivity.getString(R.string.files_new_file), null, null, null,
            mActivity.getString(R.string.files_create), value -> {
                String name = value.trim();
                try {
                    File file = new File(directory, name);
                    if (name.isEmpty() || name.contains("/") || !file.createNewFile()) throw new IOException(name);
                    refresh();
                    ScriptRunner.open(mActivity, file);
                } catch (IOException e) {
                    mActivity.showToast(mActivity.getString(R.string.files_failed), true);
                }
            });
    }

    private void add(Menu menu, int id, int title, int icon) {
        MenuItem item = menu.add(Menu.NONE, id, Menu.NONE, title);
        item.setIcon(AppCompatResources.getDrawable(mActivity, icon));
    }

    private interface Operation {
        void run() throws IOException;
    }

    private void onAction(int id, File file) {
        File parent = file.getParentFile();
        switch (id) {
            case CD:
                SessionCommands.send(mActivity, "cd " + SessionCommands.quote(file.getAbsolutePath()));
                break;
            case NEW_FILE:
                createFile(file);
                break;
            case OPEN:
                ScriptRunner.open(mActivity, file);
                break;
            case RUN:
                ScriptRunner.run(mActivity, file);
                break;
            case RENAME:
                ask(R.string.files_rename, file.getName(), name -> {
                    if (name.isEmpty() || name.contains("/")) throw new IOException(name);
                    File target = new File(parent, name);
                    if (FileOps.exists(target) || !file.renameTo(target)) throw new IOException(name);
                });
                break;
            case MOVE:
                ask(R.string.files_move, parent.getAbsolutePath(), folder -> FileOps.move(file, target(folder, file)));
                break;
            case COPY:
                ask(R.string.files_copy, parent.getAbsolutePath(), folder -> FileOps.copy(file, target(folder, file)));
                break;
            case DELETE:
                new MaterialAlertDialogBuilder(mActivity)
                    .setMessage(mActivity.getString(R.string.files_delete_confirm, file.getAbsolutePath()))
                    .setPositiveButton(R.string.files_delete, (dialog, which) -> perform(() -> FileOps.delete(file)))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
                break;
            default:
                break;
        }
    }

    private static File target(String folder, File file) throws IOException {
        if (!folder.startsWith("/")) throw new IOException(folder);
        return new File(folder, file.getName());
    }

    private interface PathOperation {
        void run(String value) throws IOException;
    }

    private void ask(int title, String initial, PathOperation operation) {
        TextInputDialog.show(mActivity, mActivity.getString(title), null,
            title == R.string.files_rename ? null : mActivity.getString(R.string.files_destination), initial,
            mActivity.getString(android.R.string.ok), value -> perform(() -> operation.run(value)));
    }

    private void perform(Operation operation) {
        new Thread(() -> {
            boolean done = true;
            try {
                operation.run();
            } catch (IOException | RuntimeException e) {
                done = false;
            }
            final boolean success = done;
            mActivity.runOnUiThread(() -> {
                if (!success) mActivity.showToast(mActivity.getString(R.string.files_failed), true);
                refresh();
            });
        }).start();
    }

    private void tint(ImageView view) {
        ImageViewCompat.setImageTintList(view, ColorStateList.valueOf(
            MaterialColors.getColor(mPath, com.google.android.material.R.attr.colorOnSurfaceVariant)));
    }

    private int dp(float value) {
        return Math.round(value * mActivity.getResources().getDisplayMetrics().density);
    }
}
