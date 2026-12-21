package com.termux.app.backup;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.termux.R;
import com.termux.app.TermuxInstaller;
import com.termux.app.ui.TextInputDialog;
import com.termux.shared.android.PermissionUtils;
import com.termux.shared.termux.TermuxConstants;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.Map;

public class BackupActivity extends AppCompatActivity {

    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_PATH = "path";
    public static final String MODE_BACKUP = "backup";
    public static final String MODE_RESTORE = "restore";

    private static final String DEFAULT_PATH = "/storage/emulated/0/Download/termux-backup.tar.gz";
    private static final String STATE_WAITING = "waiting_permission";

    private String mMode;
    private String mInitialPath;
    private boolean mStarted;
    private boolean mWaitingPermission;
    private AlertDialog mAskDialog;
    private BackupJob.Listener mListener;
    private AlertDialog mProgressDialog;
    private LinearProgressIndicator mProgressBar;
    private TextView mPercentView;
    private TextView mDetailView;

    public static Intent createIntent(Context context, String mode, @Nullable String path) {
        Intent intent = new Intent(context, BackupActivity.class);
        intent.putExtra(EXTRA_MODE, mode);
        if (path != null) intent.putExtra(EXTRA_PATH, path);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.termux.app.setup.AppTheme.applyToActivity(this);
        Intent intent = getIntent();
        mMode = MODE_RESTORE.equals(intent.getStringExtra(EXTRA_MODE)) ? MODE_RESTORE : MODE_BACKUP;
        String path = intent.getStringExtra(EXTRA_PATH);
        mInitialPath = path == null || path.trim().isEmpty() ? DEFAULT_PATH : path.trim();

        if (BackupJob.isRunning()) {
            mStarted = true;
            showProgress(BackupJob.isRestore());
        } else if (BackupJob.hasPendingResult()) {
            mStarted = true;
            showResult(messageFor(BackupJob.takePendingResult()));
        } else {
            mWaitingPermission = savedInstanceState != null && savedInstanceState.getBoolean(STATE_WAITING, false);
            if (!mWaitingPermission) ensureStorage();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_WAITING, mWaitingPermission);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (BackupJob.isRunning()) {
            if (mProgressDialog == null || !mProgressDialog.isShowing()) {
                mStarted = true;
                showProgress(BackupJob.isRestore());
            }
        } else if (!mStarted && !mWaitingPermission && (mAskDialog == null || !mAskDialog.isShowing())) {
            mMode = MODE_RESTORE.equals(intent.getStringExtra(EXTRA_MODE)) ? MODE_RESTORE : MODE_BACKUP;
            String path = intent.getStringExtra(EXTRA_PATH);
            mInitialPath = path == null || path.trim().isEmpty() ? DEFAULT_PATH : path.trim();
            ensureStorage();
        }
    }

    private boolean hasStorage() {
        return PermissionUtils.checkStoragePermission(this, false);
    }

    private void ensureStorage() {
        if (hasStorage()) {
            afterStorage();
            return;
        }
        mWaitingPermission = true;
        PermissionUtils.checkAndRequestLegacyOrManageExternalStoragePermission(
            this, PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION, true, true);
    }

    private void onStorageResult() {
        mWaitingPermission = false;
        if (isFinishing() || mStarted) return;
        if (hasStorage()) {
            afterStorage();
        } else {
            new MaterialAlertDialogBuilder(this)
                .setMessage(R.string.backup_storage_required)
                .setPositiveButton(android.R.string.ok, null)
                .setOnDismissListener(d -> finish())
                .show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) onStorageResult();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) onStorageResult();
    }

    private void afterStorage() {
        if (MODE_RESTORE.equals(mMode) && !TermuxConstants.TERMUX_STORAGE_HOME_DIR.exists())
            TermuxInstaller.setupStorageSymlinks(this);
        askPath();
    }

    private void askPath() {
        boolean restore = MODE_RESTORE.equals(mMode);
        AlertDialog dialog = TextInputDialog.show(this,
            getString(restore ? R.string.backup_dialog_restore_title : R.string.backup_dialog_backup_title),
            getString(restore ? R.string.backup_dialog_restore_message : R.string.backup_dialog_backup_message),
            getString(R.string.backup_dialog_path_hint), mInitialPath, getString(android.R.string.ok),
            text -> {
                mStarted = true;
                String path = text.trim();
                if (path.isEmpty()) path = DEFAULT_PATH;
                start(path);
            });
        mAskDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (!mStarted) finish();
        });
    }

    private void start(String path) {
        final boolean restore = MODE_RESTORE.equals(mMode);
        if (restore && !new File(path).isFile()) {
            showResult(getString(R.string.backup_file_missing, path));
            return;
        }
        if (!BackupJob.start(this, restore, path)) {
            showProgress(BackupJob.isRestore());
            return;
        }
        showProgress(restore);
    }

    private void showProgress(boolean restore) {
        View content = LayoutInflater.from(this).inflate(R.layout.dialog_progress, null, false);
        mProgressBar = content.findViewById(R.id.progress_bar);
        mPercentView = content.findViewById(R.id.progress_percent);
        mDetailView = content.findViewById(R.id.progress_detail);
        int percent = BackupJob.getPercent();
        String detail = BackupJob.getDetail();
        if (percent >= 0) {
            mProgressBar.setIndeterminate(false);
            mProgressBar.setProgressCompat(percent, false);
            mPercentView.setText(percent + "%");
        }
        mDetailView.setText(detail.isEmpty() ? getString(R.string.backup_progress_preparing) : detail);
        dismissProgress();
        mProgressDialog = new MaterialAlertDialogBuilder(this)
            .setTitle(restore ? R.string.backup_progress_restore_title : R.string.backup_progress_backup_title)
            .setView(content)
            .setCancelable(false)
            .setNegativeButton(android.R.string.cancel, (d, w) -> BackupJob.cancel())
            .create();
        mProgressDialog.show();

        mListener = new BackupJob.Listener() {
            @Override
            public void onProgress(int percent, @NonNull String detail) {
                if (mProgressBar == null) return;
                if (percent >= 0) {
                    if (mProgressBar.isIndeterminate()) mProgressBar.setIndeterminate(false);
                    mProgressBar.setProgressCompat(percent, true);
                    mPercentView.setText(percent + "%");
                }
                mDetailView.setText(detail);
            }

            @Override
            public void onFinished(@NonNull BackupJob.Result result) {
                dismissProgress();
                showResult(messageFor(result));
            }
        };
        BackupJob.setListener(mListener);
    }

    private String messageFor(BackupJob.Result result) {
        if (result.type == BackupJob.RESULT_CANCELLED) return getString(R.string.backup_cancelled);
        if (result.type == BackupJob.RESULT_DONE)
            return result.restore ? getString(R.string.backup_done_restore) : getString(R.string.backup_done_backup, result.path);
        return getString(R.string.backup_failed, result.code) + (result.detail.isEmpty() ? "" : "\n" + result.detail);
    }

    private void showResult(String message) {
        if (isFinishing() || isDestroyed()) return;
        new MaterialAlertDialogBuilder(this)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .setOnDismissListener(d -> finish())
            .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mListener != null) BackupJob.clearListener(mListener);
        dismissProgress();
    }

    private void dismissProgress() {
        AlertDialog dialog = mProgressDialog;
        mProgressDialog = null;
        if (dialog == null) return;
        try {
            if (dialog.isShowing()) dialog.dismiss();
        } catch (RuntimeException ignored) {
        }
    }
}
