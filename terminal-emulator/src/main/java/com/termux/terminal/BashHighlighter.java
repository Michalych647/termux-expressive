package com.termux.terminal;

public final class BashHighlighter {

    private static final int C_CMD = 2;
    private static final int C_STR = 3;
    private static final int C_VAR = 4;
    private static final int C_OP = 5;
    private static final int C_FLAG = 6;
    private static final int C_COMMENT = 8;
    private static final int NONE = -1;
    private static final int MAX_LENGTH = 3000;
    private static final String KEYWORDS = " if then else elif fi for in do done while until case esac function select time ! ";
    private static final String PREFIX_COMMANDS = " sudo tsu doas time env nohup xargs exec command builtin nice watch ";
    private static final String WORD_STOP = " |&;<>()'\"$";

    private BashHighlighter() {}

    public static void apply(TerminalEmulator emulator) {
        if (emulator == null || emulator.isAlternateBufferActive()) return;
        try {
            highlight(emulator);
        } catch (RuntimeException ignored) {
        }
    }

    private static void highlight(TerminalEmulator emulator) {
        TerminalBuffer buffer = emulator.getScreen();
        final int cols = emulator.getColumns();
        final int cursorRow = emulator.getCursorRow();
        final int transcript = buffer.getActiveTranscriptRows();

        int first = cursorRow;
        while (first > -transcript && cursorRow - first < 8 && buffer.isExternalRowWrapped(first - 1)) first--;
        final int rowCount = cursorRow - first + 1;

        char[] s = new char[rowCount * cols];
        for (int r = 0; r < rowCount; r++) {
            TerminalRow row = buffer.getRowAt(first + r);
            for (int c = 0; c < cols; c++) {
                int start = row.findStartOfColumn(c);
                char ch = start >= 0 && start < row.mText.length ? row.mText[start] : ' ';
                s[r * cols + c] = ch == 0 ? ' ' : ch;
            }
        }

        int p = -1;
        for (int i = 1; i < cols; i++) {
            if (s[i] == ' ' && "$#%>❯➜»λ→".indexOf(s[i - 1]) >= 0) {
                p = i + 1;
                break;
            }
        }
        if (p < 0) {
            int i = 0;
            while (i < cols && s[i] == ' ') i++;
            while (i < cols && s[i] != ' ') i++;
            while (i < cols && s[i] == ' ') i++;
            if (i >= cols) return;
            p = i;
        }

        int end = s.length;
        while (end > p && s[end - 1] == ' ') end--;
        if (end <= p || end - p > MAX_LENGTH) return;

        int[] colors = new int[end];
        for (int i = 0; i < end; i++) colors[i] = NONE;
        tokenize(s, p, end, colors);

        for (int i = p; i < end; i++) {
            TerminalRow row = buffer.getRowAt(first + i / cols);
            int c = i % cols;
            long old = row.getStyle(c);
            int current = TextStyle.decodeForeColor(old);
            int wanted = colors[i];
            if (wanted == NONE) {
                if (!isPaletteColor(current)) continue;
                wanted = TextStyle.COLOR_INDEX_FOREGROUND;
            }
            if (current == wanted) continue;
            int effect = TextStyle.decodeEffect(old) & ~(1 << 9);
            row.mStyle[c] = TextStyle.encode(wanted, TextStyle.decodeBackColor(old), effect);
        }
    }

    private static boolean isPaletteColor(int color) {
        return color == C_CMD || color == C_STR || color == C_VAR || color == C_OP || color == C_FLAG || color == C_COMMENT;
    }

    private static void fill(int[] colors, int from, int to, int color) {
        for (int i = from; i < to && i < colors.length; i++) colors[i] = color;
    }

    private static void tokenize(char[] s, int p, int end, int[] colors) {
        boolean commandPosition = true;
        int i = p;
        while (i < end) {
            char ch = s[i];
            if (ch == ' ') {
                i++;
                continue;
            }
            if (ch == '#') {
                fill(colors, i, end, C_COMMENT);
                return;
            }
            if (ch == '\'' || ch == '"') {
                int j = i + 1;
                while (j < end && s[j] != ch) {
                    if (ch == '"' && s[j] == '\\' && j + 1 < end) j++;
                    j++;
                }
                int stop = Math.min(j + 1, end);
                fill(colors, i, stop, C_STR);
                i = stop;
                commandPosition = false;
                continue;
            }
            if (ch == '$') {
                int j = i + 1;
                if (j < end && s[j] == '(') {
                    fill(colors, i, j, C_OP);
                    i = j;
                    continue;
                }
                if (j < end && s[j] == '{') {
                    while (j < end && s[j] != '}') j++;
                    j = Math.min(j + 1, end);
                } else {
                    while (j < end && (Character.isLetterOrDigit(s[j]) || s[j] == '_' || s[j] == '?' || s[j] == '@' || s[j] == '*' || s[j] == '!')) {
                        j++;
                        if (j - i == 2 && !Character.isLetterOrDigit(s[j - 1]) && s[j - 1] != '_') break;
                    }
                }
                fill(colors, i, j, C_VAR);
                i = Math.max(j, i + 1);
                commandPosition = false;
                continue;
            }
            if ("|&;<>()".indexOf(ch) >= 0) {
                fill(colors, i, i + 1, C_OP);
                if ("|&;(".indexOf(ch) >= 0) commandPosition = true;
                i++;
                continue;
            }
            int j = i;
            while (j < end && WORD_STOP.indexOf(s[j]) < 0) j++;
            if (j == i) j = i + 1;
            String word = new String(s, i, j - i);
            if (commandPosition) {
                if (KEYWORDS.contains(" " + word + " ")) {
                    fill(colors, i, j, C_OP);
                } else if (word.indexOf('=') > 0 && Character.isLetter(word.charAt(0))) {
                    fill(colors, i, j, NONE);
                } else {
                    fill(colors, i, j, C_CMD);
                    commandPosition = PREFIX_COMMANDS.contains(" " + word + " ");
                }
            } else if (s[i] == '-') {
                fill(colors, i, j, C_FLAG);
            }
            i = j;
        }
    }
}
