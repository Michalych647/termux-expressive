package com.termux.app.files;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.shared.termux.TermuxConstants;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.net.ServerSocket;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class ScriptRunner {

    private static final Map<String, String[]> RUNNERS = new HashMap<>();

    static {
        add("py pyw", "python", "python \"$1\"");
        add("sh bash", "bash", "bash \"$1\"");
        add("zsh", "zsh", "zsh \"$1\"");
        add("fish", "fish", "fish \"$1\"");
        add("js mjs cjs", "nodejs", "node \"$1\"", "node");
        add("ts", "nodejs", "npx -y tsx \"$1\"", "node");
        add("rb", "ruby", "ruby \"$1\"");
        add("pl pm", "perl", "perl \"$1\"");
        add("php", "php", "php \"$1\"");
        add("lua", "lua54", "lua5.4 \"$1\"", "lua5.4");
        add("c", "clang", "clang \"$1\" -o \"$2\" -lm && \"$2\"");
        add("cpp cc cxx", "clang", "clang++ \"$1\" -o \"$2\" && \"$2\"", "clang++");
        add("rs", "rust", "rustc \"$1\" -o \"$2\" && \"$2\"", "rustc");
        add("go", "golang", "go run \"$1\"", "go");
        add("java", "openjdk-21", "java \"$1\"", "java");
        add("kt", "kotlin", "kotlinc \"$1\" -include-runtime -d \"$2.jar\" && java -jar \"$2.jar\"", "kotlinc");
        add("kts", "kotlin", "kotlinc -script \"$1\"", "kotlinc");
        add("dart", "dart", "dart run \"$1\"");
        add("swift", "swift", "swift \"$1\"");
        add("ex exs", "elixir", "elixir \"$1\"");
        add("erl", "erlang", "escript \"$1\"", "escript");
        add("hs", "ghc", "runghc \"$1\"", "runghc");
        add("nim", "nim", "nim r \"$1\"");
        add("zig", "zig", "zig run \"$1\"");
        add("cr", "crystal", "crystal run \"$1\"");
        add("d", "ldc", "ldc2 -run \"$1\"", "ldc2");
        add("jl", "julia", "julia \"$1\"");
        add("r", "r-base", "Rscript \"$1\"", "Rscript");
        add("tcl", "tcl", "tclsh \"$1\"", "tclsh");
        add("awk", "gawk", "awk -f \"$1\"", "awk");
        add("f90 f95 f", "flang", "flang \"$1\" -o \"$2\" && \"$2\"");
        add("ml", "ocaml", "ocaml \"$1\"");
        add("scm", "guile", "guile \"$1\"");
        add("lisp", "ecl", "ecl --shell \"$1\"");
    }

    private ScriptRunner() {}

    private static void add(String extensions, String pkg, String command) {
        add(extensions, pkg, command, command.substring(0, command.indexOf(' ')));
    }

    private static void add(String extensions, String pkg, String command, String binary) {
        for (String extension : extensions.split(" ")) RUNNERS.put(extension, new String[]{pkg, command, binary});
    }

    public static void open(TermuxActivity activity, File file) {
        String bin = TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/";
        String editor = new File(bin + "nano").exists() ? "nano"
            : new File(bin + "vim").exists() ? "vim" : null;
        String path = SessionCommands.quote(file.getAbsolutePath());
        SessionCommands.send(activity, editor != null ? editor + " " + path : "pkg install -y nano && nano " + path);
    }

    public static boolean canRun(File file) {
        String extension = extension(file);
        return extension.equals("html") || extension.equals("htm") || RUNNERS.containsKey(extension) || shebang(file) != null;
    }

    public static void run(TermuxActivity activity, File file) {
        String extension = extension(file);
        if (extension.equals("html") || extension.equals("htm")) {
            serve(activity, file);
            return;
        }
        String[] runner = RUNNERS.get(extension);
        String script;
        if (runner != null) {
            script = "command -v " + runner[2] + " >/dev/null || pkg install -y " + runner[0] + " || exit 1; " + runner[1];
        } else {
            String shebang = shebang(file);
            if (shebang == null) {
                activity.showToast(activity.getString(R.string.files_no_runner), false);
                return;
            }
            script = shebang + " \"$1\"";
        }
        File parent = file.getParentFile();
        String command = "bash -c " + SessionCommands.quote(script) + " run " + SessionCommands.quote(file.getAbsolutePath())
            + " " + SessionCommands.quote(TermuxConstants.TERMUX_TMP_PREFIX_DIR_PATH + "/run-output");
        if (parent != null) command = "cd " + SessionCommands.quote(parent.getAbsolutePath()) + " && " + command;
        SessionCommands.send(activity, command);
    }

    private static void serve(TermuxActivity activity, File file) {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        } catch (IOException e) {
            port = 8000;
        }
        final String url = "http://127.0.0.1:" + port + "/" + android.net.Uri.encode(file.getName());
        final String script = "command -v python >/dev/null || pkg install -y python || exit 1; (sleep 1; termux-open-url \"$2\") & python -m http.server "
            + port + " --bind 127.0.0.1 -d \"$1\"";
        new MaterialAlertDialogBuilder(activity)
            .setMessage(activity.getString(R.string.files_open_browser, url))
            .setPositiveButton(android.R.string.yes, (dialog, which) -> SessionCommands.send(activity,
                "bash -c " + SessionCommands.quote(script) + " run " + SessionCommands.quote(file.getParent()) + " " + SessionCommands.quote(url)))
            .setNegativeButton(android.R.string.no, null)
            .show();
    }

    private static String extension(File file) {
        String name = file.getName();
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private static String shebang(File file) {
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            char[] head = new char[256];
            int read = reader.read(head);
            if (read < 3 || head[0] != '#' || head[1] != '!') return null;
            String line = new String(head, 2, read - 2).split("\n", 2)[0].trim();
            String[] parts = line.split("\\s+");
            String program = parts[0].substring(parts[0].lastIndexOf('/') + 1);
            int argument = 1;
            if (program.equals("env")) {
                while (argument < parts.length && parts[argument].startsWith("-")) argument++;
                if (argument >= parts.length) return null;
                program = parts[argument];
            }
            if (!program.matches("[A-Za-z0-9._+-]+")) return null;
            return program;
        } catch (IOException e) {
            return null;
        }
    }
}
