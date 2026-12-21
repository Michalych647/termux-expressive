package com.termux.app.backup;

import android.content.Context;

import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class BackupScripts {

    private BackupScripts() {}

    public static void install(Context context) {
        File binDir = new File(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH);
        if (!binDir.isDirectory()) return;
        write(new File(binDir, "termux-backup"), script("backup"));
        write(new File(binDir, "termux-restore"), script("restore"));
        write(new File(binDir, "termux-change-repo"), "#!" + TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/sh\n"
            + "exec am start --user 0 -n " + TermuxConstants.TERMUX_PACKAGE_NAME + "/" + TermuxConstants.TERMUX_PACKAGE_NAME
            + ".app.mirror.MirrorActivity >/dev/null 2>&1\n");
    }

    private static String script(String mode) {
        return "#!" + TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/sh\n"
            + "exec am start --user 0 -n " + TermuxConstants.TERMUX_PACKAGE_NAME + "/" + TermuxConstants.TERMUX_PACKAGE_NAME
            + ".app.backup.BackupActivity --es mode " + mode + " ${1:+--es path \"$1\"} >/dev/null 2>&1\n";
    }

    private static void write(File file, String content) {
        try {
            byte[] data = content.getBytes(StandardCharsets.UTF_8);
            if (file.isFile() && file.length() == data.length && file.canExecute()) {
                java.io.FileInputStream in = new java.io.FileInputStream(file);
                byte[] current = new byte[data.length];
                int read = 0;
                while (read < current.length) {
                    int n = in.read(current, read, current.length - read);
                    if (n < 0) break;
                    read += n;
                }
                in.close();
                if (java.util.Arrays.equals(current, data)) return;
            }
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(data);
            }
            file.setReadable(true, false);
            file.setExecutable(true, false);
            file.setWritable(true, true);
        } catch (IOException ignored) {
        }
    }
}
