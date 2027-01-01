package com.termux.app.files;

import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

final class FileOps {

    private FileOps() {}

    static boolean isLink(File file) {
        try {
            return OsConstants.S_ISLNK(Os.lstat(file.getPath()).st_mode);
        } catch (ErrnoException e) {
            return false;
        }
    }

    static boolean exists(File file) {
        return file.exists() || isLink(file);
    }

    static void delete(File file) throws IOException {
        if (!isLink(file) && file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) throw new IOException(file.getPath());
            for (File child : children) delete(child);
        }
        if (!file.delete()) throw new IOException(file.getPath());
    }

    static void copy(File source, File target) throws IOException {
        check(source, target);
        try {
            copyTree(source, target);
        } catch (IOException e) {
            if (exists(target)) delete(target);
            throw e;
        }
    }

    static void move(File source, File target) throws IOException {
        check(source, target);
        if (source.renameTo(target)) return;
        copy(source, target);
        delete(source);
    }

    private static void check(File source, File target) throws IOException {
        if (exists(target)) throw new IOException(target.getPath());
        File parent = target.getParentFile();
        if (parent == null || !parent.isDirectory()) throw new IOException(target.getPath());
        if (!isLink(source) && source.isDirectory()
            && (parent.getCanonicalPath() + "/").startsWith(source.getCanonicalPath() + "/"))
            throw new IOException(target.getPath());
    }

    private static void copyTree(File source, File target) throws IOException {
        if (isLink(source)) {
            try {
                Os.symlink(Os.readlink(source.getPath()), target.getPath());
            } catch (ErrnoException e) {
                throw new IOException(e);
            }
        } else if (source.isDirectory()) {
            if (!target.mkdir()) throw new IOException(target.getPath());
            File[] children = source.listFiles();
            if (children == null) throw new IOException(source.getPath());
            for (File child : children) copyTree(child, new File(target, child.getName()));
        } else if (source.isFile()) {
            try (InputStream in = new FileInputStream(source); OutputStream out = new FileOutputStream(target)) {
                byte[] buffer = new byte[65536];
                int read;
                while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            }
            if (source.canExecute()) target.setExecutable(true);
        } else {
            throw new IOException(source.getPath());
        }
    }
}
