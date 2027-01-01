package com.termux.app.terminal;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.ui.TextInputDialog;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalSession;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SessionExporter {

    private static final String DEFAULT_DIRECTORY = "/storage/emulated/0/Download";
    private static final Pattern PROMPT = Pattern.compile(
        "^(?:[^\\s$#][^$#❯➜»]{0,60})?[$❯➜»](?: .*)?$|^[^#]{0,60}[~/][^#]{0,40}# .*$");

    private SessionExporter() {}

    public static void show(TermuxActivity activity, TerminalSession session) {
        if (session == null) return;
        TextInputDialog.show(activity, activity.getString(R.string.title_export_session), null,
            activity.getString(R.string.hint_export_directory), DEFAULT_DIRECTORY,
            activity.getString(R.string.session_menu_export), path -> export(activity, session, path.trim()));
    }

    private static void export(TermuxActivity activity, TerminalSession session, String path) {
        TerminalEmulator emulator = session.getEmulator();
        if (emulator == null) return;
        final String text = format(emulator.getScreen().getTranscriptTextWithFullLinesJoined());
        final File directory = new File(path.isEmpty() ? DEFAULT_DIRECTORY : path);
        String name = session.mSessionName == null ? "" : session.mSessionName.replaceAll("[^\\p{L}\\p{N}._-]", "_");
        if (name.isEmpty()) name = "session";
        final File file = new File(directory, name + "-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".txt");

        new Thread(() -> {
            boolean saved = false;
            if (directory.isDirectory() || directory.mkdirs()) {
                try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                    writer.write(text);
                    saved = true;
                } catch (IOException ignored) {
                }
            }
            final boolean success = saved;
            activity.runOnUiThread(() -> {
                if (success) {
                    activity.showToast(activity.getString(R.string.msg_session_exported, file.getAbsolutePath()), true);
                } else {
                    activity.showToast(activity.getString(R.string.msg_session_export_failed, directory.getAbsolutePath()), true);
                    activity.requestStoragePermission(false);
                }
            });
        }).start();
    }

    private static String format(String transcript) {
        StringBuilder out = new StringBuilder();
        for (String line : transcript.split("\n", -1)) {
            if (out.length() > 0 && PROMPT.matcher(line).matches()) out.append('\n');
            out.append(line).append('\n');
        }
        return out.toString();
    }
}
