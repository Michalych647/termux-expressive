package com.termux.app.files;

import android.system.Os;
import android.system.OsConstants;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.terminal.TerminalSession;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

public final class SessionCommands {

    private SessionCommands() {}

    public static String quote(String value) {
        boolean control = false;
        for (int i = 0; i < value.length(); i++) control |= Character.isISOControl(value.charAt(i));
        if (!control) return "'" + value.replace("'", "'\\''") + "'";
        StringBuilder out = new StringBuilder("$'");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\'' || c == '\\') out.append('\\').append(c);
            else if (Character.isISOControl(c)) out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('\'').toString();
    }

    public static void send(TermuxActivity activity, String command) {
        TerminalSession session = activity.getCurrentSession();
        if (session == null || !session.isRunning()) return;
        int foreground = foregroundGroup(session.getPid());
        if (foreground <= 0) {
            if (hasSharedGroupChild(session.getPid())) {
                activity.showToast(activity.getString(R.string.files_session_not_shell), true);
                return;
            }
            write(activity, session, command);
            return;
        }
        new MaterialAlertDialogBuilder(activity)
            .setMessage(R.string.files_busy)
            .setPositiveButton(android.R.string.yes, (dialog, which) -> {
                signal(foreground, OsConstants.SIGTERM);
                activity.getTerminalView().postDelayed(() -> {
                    if (foregroundGroup(session.getPid()) == foreground) signal(foreground, OsConstants.SIGKILL);
                    activity.getTerminalView().postDelayed(() -> {
                        if (session.isRunning() && foregroundGroup(session.getPid()) <= 0) write(activity, session, command);
                    }, 400);
                }, 600);
            })
            .setNegativeButton(android.R.string.no, null)
            .show();
    }

    private static void write(TermuxActivity activity, TerminalSession session, String command) {
        session.write("\u0015" + command + "\r");
        activity.getDrawer().closeDrawers();
    }

    private static void signal(int group, int signal) {
        try {
            Os.kill(-group, signal);
        } catch (Exception ignored) {
        }
    }

    private static boolean hasSharedGroupChild(int shellPid) {
        File[] entries = new File("/proc").listFiles();
        if (entries == null) return false;
        for (File entry : entries) {
            if (!Character.isDigit(entry.getName().charAt(0))) continue;
            try (BufferedReader reader = new BufferedReader(new FileReader(new File(entry, "stat")))) {
                String stat = reader.readLine();
                String[] fields = stat.substring(stat.lastIndexOf(')') + 2).split(" ");
                if (!fields[0].equals("Z") && Integer.parseInt(fields[1]) == shellPid && Integer.parseInt(fields[2]) == shellPid) return true;
            } catch (IOException | RuntimeException ignored) {
            }
        }
        return false;
    }

    private static int foregroundGroup(int shellPid) {
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/" + shellPid + "/stat"))) {
            String stat = reader.readLine();
            String[] fields = stat.substring(stat.lastIndexOf(')') + 2).split(" ");
            int group = Integer.parseInt(fields[2]);
            int foreground = Integer.parseInt(fields[5]);
            return foreground > 1 && foreground != group ? foreground : 0;
        } catch (IOException | RuntimeException e) {
            return 0;
        }
    }
}
