package com.termux.app.backup;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.shared.termux.TermuxConstants;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.Map;

public final class BackupJob {

    public static final int RESULT_DONE = 0;
    public static final int RESULT_CANCELLED = 1;
    public static final int RESULT_FAILED = 2;

    public static final class Result {
        public final int type;
        public final boolean restore;
        public final String path;
        public final int code;
        public final String detail;

        Result(int type, boolean restore, String path, int code, String detail) {
            this.type = type;
            this.restore = restore;
            this.path = path;
            this.code = code;
            this.detail = detail;
        }
    }

    public interface Listener {
        void onProgress(int percent, @NonNull String detail);
        void onFinished(@NonNull Result result);
    }

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());

    private static boolean sRunning;
    private static boolean sRestore;
    private static int sPercent = -1;
    private static String sDetail = "";
    private static Result sPendingResult;
    private static Listener sListener;
    private static volatile boolean sCancelled;
    private static volatile Process sProcess;

    private BackupJob() {}

    public static synchronized boolean isRunning() {
        return sRunning;
    }

    public static synchronized boolean isRestore() {
        return sRestore;
    }

    public static synchronized int getPercent() {
        return sPercent;
    }

    @NonNull
    public static synchronized String getDetail() {
        return sDetail;
    }

    @Nullable
    public static synchronized Result takePendingResult() {
        Result result = sPendingResult;
        sPendingResult = null;
        return result;
    }

    public static synchronized boolean hasPendingResult() {
        return sPendingResult != null;
    }

    public static synchronized void setListener(@Nullable Listener listener) {
        sListener = listener;
    }

    public static synchronized void clearListener(@NonNull Listener listener) {
        if (sListener == listener) sListener = null;
    }

    public static void cancel() {
        sCancelled = true;
        Process process = sProcess;
        if (process != null) process.destroy();
    }

    public static synchronized boolean start(@NonNull Context context, boolean restore, @NonNull String path) {
        if (sRunning) return false;
        sRunning = true;
        sRestore = restore;
        sPercent = -1;
        sDetail = "";
        sPendingResult = null;
        sCancelled = false;
        final Context appContext = context.getApplicationContext();
        new Thread(() -> run(appContext, restore, path), "termux-backup").start();
        return true;
    }

    private static ProcessBuilder newProcess(String... command) {
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(new File(TermuxConstants.TERMUX_FILES_DIR_PATH));
        builder.redirectErrorStream(true);
        Map<String, String> env = builder.environment();
        env.put("PATH", TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + ":" + env.getOrDefault("PATH", ""));
        env.put("HOME", TermuxConstants.TERMUX_HOME_DIR_PATH);
        env.put("PREFIX", TermuxConstants.TERMUX_PREFIX_DIR_PATH);
        env.put("TMPDIR", TermuxConstants.TERMUX_PREFIX_DIR_PATH + "/tmp");
        env.put("LANG", "en_US.UTF-8");
        return builder;
    }

    private static long countEntries() {
        try {
            Process process = newProcess(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/sh", "-c", "find ./home ./usr | wc -l").start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line = reader.readLine();
                process.waitFor();
                return line == null ? 0 : Long.parseLong(line.trim());
            }
        } catch (Exception e) {
            return 0;
        }
    }

    private static void run(Context appContext, boolean restore, String path) {
        String tar = TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/tar";
        String filesDir = TermuxConstants.TERMUX_FILES_DIR_PATH;
        int exit = -1;
        String lastLine = "";
        try {
            long total;
            Process process;
            final long[] fed = {0};
            if (restore) {
                total = new File(path).length();
                process = newProcess(tar, "-zxvf", "-", "-C", filesDir, "--recursive-unlink", "--preserve-permissions").start();
                sProcess = process;
                final Process target = process;
                final String source = path;
                Thread feeder = new Thread(() -> {
                    try (InputStream in = new FileInputStream(source); OutputStream out = target.getOutputStream()) {
                        byte[] buffer = new byte[64 * 1024];
                        int n;
                        while ((n = in.read(buffer)) > 0) {
                            out.write(buffer, 0, n);
                            fed[0] += n;
                        }
                    } catch (Exception ignored) {
                    }
                });
                feeder.start();
            } else {
                File parent = new File(path).getParentFile();
                if (parent != null) parent.mkdirs();
                total = countEntries();
                process = newProcess(tar, "-zcvf", path, "-C", filesDir, "./home", "./usr").start();
                sProcess = process;
            }

            long lines = 0;
            long lastUpdate = 0;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    lines++;
                    lastLine = line;
                    long now = System.currentTimeMillis();
                    if (now - lastUpdate > 150) {
                        lastUpdate = now;
                        long done = restore ? fed[0] : lines;
                        int percent = total > 0 ? (int) Math.min(99, done * 100 / total) : -1;
                        publish(percent, line);
                    }
                }
            }
            exit = process.waitFor();
        } catch (Exception e) {
            lastLine = e.getMessage() == null ? e.toString() : e.getMessage();
        } finally {
            sProcess = null;
        }

        final boolean cancelled = sCancelled;
        if (cancelled && !restore) new File(path).delete();
        final boolean success = !cancelled && (exit == 0 || (!restore && exit == 1));
        if (restore && success) {
            try {
                com.termux.app.setup.TerminalAppearance.ensureApplied(appContext);
            } catch (Exception ignored) {
            }
        }
        final Result result = new Result(cancelled ? RESULT_CANCELLED : success ? RESULT_DONE : RESULT_FAILED,
            restore, path, exit, lastLine);
        HANDLER.post(() -> {
            finish(result);
            if (restore && success) closeApp(appContext);
        });
    }

    private static void closeApp(Context context) {
        android.widget.Toast.makeText(context, com.termux.R.string.backup_done_restore, android.widget.Toast.LENGTH_LONG).show();
        HANDLER.postDelayed(() -> {
            try {
                context.startService(new android.content.Intent(context, com.termux.app.TermuxService.class)
                    .setAction(com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_SERVICE.ACTION_STOP_SERVICE));
            } catch (RuntimeException ignored) {
            }
            android.app.ActivityManager manager = (android.app.ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            for (android.app.ActivityManager.AppTask task : manager.getAppTasks()) task.finishAndRemoveTask();
            HANDLER.postDelayed(() -> android.os.Process.killProcess(android.os.Process.myPid()), 800);
        }, 2000);
    }

    private static void publish(int percent, String line) {
        HANDLER.post(() -> {
            Listener listener;
            synchronized (BackupJob.class) {
                if (!sRunning) return;
                if (percent >= 0) sPercent = percent;
                sDetail = line;
                listener = sListener;
            }
            if (listener != null) listener.onProgress(percent, line);
        });
    }

    private static void finish(Result result) {
        Listener listener;
        synchronized (BackupJob.class) {
            sRunning = false;
            sPercent = -1;
            sDetail = "";
            listener = sListener;
            if (listener == null) sPendingResult = result;
        }
        if (listener != null) listener.onFinished(result);
    }
}
