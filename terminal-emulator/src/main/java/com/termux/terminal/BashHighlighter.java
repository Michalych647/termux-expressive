package com.termux.terminal;

public final class BashHighlighter {

    private static final long MARK = 1L << 11;
    private static final int MAX_LENGTH = 3000;
    private static final int MAX_SCROLLED_ROWS = 1000;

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
        final int rows = emulator.mRows;
        final int transcript = buffer.getActiveTranscriptRows();

        int row = -Math.min(Math.min(emulator.getScrollCounter(), MAX_SCROLLED_ROWS), transcript);
        for (int i = 0; i < 20 && row > -transcript && buffer.isExternalRowWrapped(row - 1); i++) row--;

        SyntaxColors syntax = new SyntaxColors();
        StringBuilder line = new StringBuilder();
        while (row < rows) {
            final int first = row;
            line.setLength(0);
            boolean wrapped;
            do {
                TerminalRow terminalRow = buffer.getRowAt(row);
                for (int c = 0; c < cols; c++) {
                    int start = terminalRow.findStartOfColumn(c);
                    char ch = start >= 0 && start < terminalRow.mText.length ? terminalRow.mText[start] : ' ';
                    line.append(ch == 0 ? ' ' : ch);
                }
                wrapped = buffer.isExternalRowWrapped(row);
                row++;
            } while (wrapped && row < rows && line.length() < MAX_LENGTH);

            int end = line.length();
            while (end > 0 && line.charAt(end - 1) == ' ') end--;
            int[] colors = syntax.colorize(line.substring(0, end));

            for (int i = 0; i < line.length(); i++) {
                paint(buffer.getRowAt(first + i / cols), i % cols, i < colors.length ? colors[i] : SyntaxColors.NONE);
            }
        }
    }

    private static void paint(TerminalRow row, int column, int wanted) {
        long old = row.getStyle(column);
        if (TextStyle.isTerminalBitmap(old)) return;
        boolean marked = (old & MARK) != 0;
        if (!marked) {
            if (wanted == SyntaxColors.NONE) return;
            if (TextStyle.decodeForeColor(old) != TextStyle.COLOR_INDEX_FOREGROUND
                || TextStyle.decodeBackColor(old) != TextStyle.COLOR_INDEX_BACKGROUND
                || (TextStyle.decodeEffect(old) & TextStyle.CHARACTER_ATTRIBUTE_INVERSE) != 0) return;
        }
        int color = wanted == SyntaxColors.NONE ? TextStyle.COLOR_INDEX_FOREGROUND : wanted;
        long style = TextStyle.encode(color, TextStyle.decodeBackColor(old), TextStyle.decodeEffect(old));
        if (wanted != SyntaxColors.NONE) style |= MARK;
        row.mStyle[column] = style;
    }
}
