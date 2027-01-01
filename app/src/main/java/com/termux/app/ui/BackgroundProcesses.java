package com.termux.app.ui;

import android.content.Context;
import android.system.Os;
import android.system.OsConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.TermuxService;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class BackgroundProcesses {

    public static final class Item {
        public final int pid;
        public final String name;

        Item(int pid, String name) {
            this.pid = pid;
            this.name = name;
        }
    }

    private BackgroundProcesses() {}

    public static List<Item> list(TermuxService service) {
        List<Item> items = new ArrayList<>();
        Set<Integer> excluded = new HashSet<>();
        excluded.add(android.os.Process.myPid());
        if (service != null) {
            List<TermuxSession> sessions = new ArrayList<>(service.getTermuxSessions());
            for (TermuxSession session : sessions) {
                if (session.getTerminalSession() != null)
                    excluded.add(session.getTerminalSession().getPid());
            }
        }

        int myUid = android.os.Process.myUid();
        File[] entries = new File("/proc").listFiles();
        if (entries == null) return items;

        for (File entry : entries) {
            String entryName = entry.getName();
            if (entryName.isEmpty() || !Character.isDigit(entryName.charAt(0))) continue;
            int pid;
            try {
                pid = Integer.parseInt(entryName);
            } catch (NumberFormatException e) {
                continue;
            }
            if (excluded.contains(pid)) continue;

            try {
                if (Os.stat(entry.getPath()).st_uid != myUid) continue;
                String stat = readFirstLine(new File(entry, "stat"));
                if (stat == null) continue;
                int close = stat.lastIndexOf(')');
                if (close < 0) continue;
                String[] fields = stat.substring(close + 2).split(" ");
                if (fields.length < 6) continue;
                if (fields[0].equals("Z") || fields[0].equals("X")) continue;
                if (Integer.parseInt(fields[1]) == android.os.Process.myPid()) continue;
                int pgrp = Integer.parseInt(fields[2]);
                int tpgid = Integer.parseInt(fields[5]);
                if (tpgid == pgrp) continue;

                String name = readCmdline(new File(entry, "cmdline"));
                if (name.isEmpty()) {
                    int open = stat.indexOf('(');
                    name = open >= 0 && close > open ? stat.substring(open + 1, close) : String.valueOf(pid);
                }
                items.add(new Item(pid, name));
            } catch (Exception ignored) {
            }
        }
        return items;
    }

    public static void kill(int pid) {
        if (pid <= 1 || pid == android.os.Process.myPid()) return;
        try {
            Os.kill(pid, OsConstants.SIGKILL);
        } catch (Exception ignored) {
        }
    }

    private static String readFirstLine(File file) {
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            return reader.readLine();
        } catch (IOException e) {
            return null;
        }
    }

    private static String readCmdline(File file) {
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            StringBuilder text = new StringBuilder();
            char[] buffer = new char[4096];
            int read;
            while (text.length() < 65536 && (read = reader.read(buffer)) > 0) text.append(buffer, 0, read);
            return text.toString().replace('\0', ' ').trim();
        } catch (IOException e) {
            return "";
        }
    }

    public static class Adapter extends ArrayAdapter<Item> {

        public interface Killer {
            void onKill(Item item);
        }

        private final Killer mKiller;
        private final List<Item> mAll = new ArrayList<>();
        private String mQuery = "";

        public Adapter(@NonNull Context context, Killer killer) {
            super(context, R.layout.item_background_process, new ArrayList<>());
            mKiller = killer;
        }

        public void setItems(List<Item> items) {
            mAll.clear();
            mAll.addAll(items);
            applyQuery();
        }

        public void setQuery(String query) {
            mQuery = query.trim().toLowerCase(java.util.Locale.ROOT);
            applyQuery();
        }

        private void applyQuery() {
            List<Item> items = new ArrayList<>();
            for (Item item : mAll) {
                if (item.name.toLowerCase(java.util.Locale.ROOT).contains(mQuery) || String.valueOf(item.pid).contains(mQuery))
                    items.add(item);
            }
            if (items.size() == getCount()) {
                boolean same = true;
                for (int i = 0; i < items.size(); i++) {
                    Item current = getItem(i);
                    Item next = items.get(i);
                    if (current == null || current.pid != next.pid || !current.name.equals(next.name)) {
                        same = false;
                        break;
                    }
                }
                if (same) return;
            }
            setNotifyOnChange(false);
            clear();
            addAll(items);
            notifyDataSetChanged();
            setNotifyOnChange(true);
        }

        @NonNull
        @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            View row = convertView != null ? convertView
                : LayoutInflater.from(getContext()).inflate(R.layout.item_background_process, parent, false);
            Item item = getItem(position);
            if (item == null) return row;
            ((TextView) row.findViewById(R.id.process_name)).setText(item.name);
            ((TextView) row.findViewById(R.id.process_pid)).setText("PID " + item.pid);
            ImageButton kill = row.findViewById(R.id.process_kill);
            kill.setOnClickListener(v -> mKiller.onKill(item));
            return row;
        }
    }
}
