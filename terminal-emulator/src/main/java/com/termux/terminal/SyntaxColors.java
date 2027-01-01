package com.termux.terminal;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class SyntaxColors {

    static final int NONE = -1;
    static final int ERROR = 1;
    static final int COMMAND = 2;
    static final int STRING = 3;
    static final int FLAG = 4;
    static final int KEYWORD = 5;
    static final int VARIABLE = 6;
    static final int COMMENT = 8;
    static final int ASSIGNMENT = 9;
    static final int SUCCESS = 10;
    static final int NUMBER = 11;
    static final int PATH = 12;
    static final int OPERATOR = 13;
    static final int BUILTIN = 14;

    private static final Pattern PROMPT = Pattern.compile(
        "^(?:\\([^()]{1,40}\\) )?(?:"
            + "(?:[\\w.-]+@[\\w.-]+[: ])?[~/][^$#<>|]{0,80}?[$#]"
            + "|[\\w.-]+@[\\w.-]+[#$]"
            + "|(?:ba|z)?sh(?:-[\\d.]+)?[$#]"
            + "|\\$"
        + "|[a-z][a-z0-9@.-]*%"
            + "|➜ +[^ ]+(?: git:\\([^)]*\\))?(?: ✗)?"
            + "|(?:[~/][^ ]* )?[❯»λ]"
            + ")(?: |$)");

    private static final Set<String> KEYWORDS = set("if then else elif fi for in do done while until case esac function select time coproc ! [[ ]] { }");
    private static final Set<String> KEYWORDS_BEFORE_COMMAND = set("if then else elif do while until time coproc ! {");
    private static final Set<String> BUILTINS = set("cd echo printf export source . alias unalias read set unset shift return exit break continue eval exec trap test [ pwd pushd popd dirs jobs fg bg kill wait local declare typeset readonly let type hash help history umask ulimit getopts true false command builtin enable shopt complete logout");
    private static final Set<String> PREFIXES = set("sudo tsu doas env nohup xargs exec command builtin nice watch proot-distro-run");

    private static final Pattern URL = Pattern.compile("\\b(?:https?|ftp|file)://[^\\s\"'<>`]+[^\\s\"'<>`.,;:!?)\\]}]");
    private static final Pattern PATHS = Pattern.compile("(?<![\\w.:/~-])(?:~|\\.{1,2})?/(?:[\\w.+@%-]+/)*[\\w.+@%-]+/?");
    private static final Pattern NUMBERS = Pattern.compile("(?<![\\w.-])(?:0x[0-9a-fA-F]+|\\d+(?:[.,:]\\d+)*(?: ?(?:[KMGT]i?B(?:/s)?|kB(?:/s)?)|%|ms|s)?)(?![\\w-]|\\.\\w)");
    private static final Pattern ERRORS = Pattern.compile("(?<![\\w./-])(?<!\\b(?:0|[Nn]o) )(?:errors?|fatal|failed|failures?|denied|exception|panic|traceback|segmentation fault|not found|no such file or directory|cannot|unable to|ошибка|[A-Za-z]+(?:Error|Exception))(?![\\w/-]|\\.\\w)", Pattern.CASE_INSENSITIVE);
    private static final Pattern WARNINGS = Pattern.compile("(?<![\\w./-])(?<!\\b(?:0|[Nn]o) )(?:warnings?|warn|deprecated|предупреждение)(?![\\w/-]|\\.\\w)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SUCCESSES = Pattern.compile("(?<![\\w./-])(?:OK|PASS(?:ED)?|SUCCESS(?:FUL)?|[Ss]uccess(?:fully|ful)?|passed|[Dd]one|успешно)(?![\\w/-]|\\.\\w)");
    private static final Pattern APT = Pattern.compile("^([EW]): ");

    private boolean mContinuation;
    private char mQuote;
    private boolean mDiff;

    private static Set<String> set(String words) {
        return new HashSet<>(Arrays.asList(words.split(" ")));
    }

    int[] colorize(String line) {
        int[] colors = new int[line.length()];
        Arrays.fill(colors, NONE);
        Matcher prompt = PROMPT.matcher(line);
        if (prompt.find()) {
            mDiff = false;
            mQuote = 0;
            int end = prompt.end();
            int symbol = line.substring(0, end).trim().length() - 1;
            if (symbol >= 0 && "$#%❯»λ".indexOf(line.charAt(symbol)) >= 0) {
                fill(colors, 0, symbol, PATH);
                fill(colors, symbol, symbol + 1, SUCCESS);
            } else {
                fill(colors, 0, end, PATH);
            }
            command(line, end, colors);
        } else if (mContinuation && line.startsWith("> ")) {
            fill(colors, 0, 1, OPERATOR);
            int start = 2;
            if (mQuote != 0) {
                int close = line.indexOf(mQuote, start);
                if (close < 0) {
                    fill(colors, start, line.length(), STRING);
                    return colors;
                }
                fill(colors, start, close + 1, STRING);
                start = close + 1;
                mQuote = 0;
            }
            command(line, start, colors);
        } else {
            mContinuation = false;
            mQuote = 0;
            output(line, colors);
        }
        return colors;
    }

    private static void fill(int[] colors, int from, int to, int color) {
        for (int i = Math.max(from, 0); i < to && i < colors.length; i++) colors[i] = color;
    }

    private void command(String s, int start, int[] colors) {
        int end = s.length();
        boolean commandPosition = true;
        boolean prefixed = false;
        boolean redirect = false;
        boolean open = false;
        int i = start;
        while (i < end) {
            char ch = s.charAt(i);
            if (ch == ' ') {
                i++;
                continue;
            }
            boolean wordStart = i == start || " ;|&(".indexOf(s.charAt(i - 1)) >= 0;
            if (ch == '#' && wordStart) {
                fill(colors, i, end, COMMENT);
                break;
            }
            if (ch == '\'' || ch == '"' || ch == '`') {
                if (ch == '`') {
                    fill(colors, i, i + 1, OPERATOR);
                    commandPosition = true;
                    i++;
                    continue;
                }
                boolean ansi = ch == '\'' && i > start && s.charAt(i - 1) == '$';
                int j = i + 1;
                while (j < end && s.charAt(j) != ch) {
                    if ((ch == '"' || ansi) && s.charAt(j) == '\\') j++;
                    j++;
                }
                open = j >= end;
                if (open) mQuote = ch;
                int stop = Math.min(j + 1, end);
                fill(colors, i, stop, STRING);
                if (ch == '"') {
                    for (int k = i + 1; k < stop; k++) {
                        if (s.charAt(k) == '\\') k++;
                        else if (s.charAt(k) == '$') {
                            int after = variable(s, k);
                            if (after > k + 1) {
                                fill(colors, k, after, VARIABLE);
                                k = after - 1;
                            }
                        }
                    }
                }
                i = stop;
                commandPosition = false;
                redirect = false;
                continue;
            }
            if (ch == '$') {
                if (s.startsWith("$(", i)) {
                    int length = s.startsWith("$((", i) ? 3 : 2;
                    fill(colors, i, i + length, OPERATOR);
                    commandPosition = length == 2;
                    i += length;
                    continue;
                }
                if (i + 1 < end && (s.charAt(i + 1) == '\'' || s.charAt(i + 1) == '"')) {
                    fill(colors, i, i + 1, STRING);
                    i++;
                    continue;
                }
                int after = variable(s, i);
                if (after > i + 1) fill(colors, i, after, VARIABLE);
                i = after;
                commandPosition = false;
                redirect = false;
                continue;
            }
            if ("|&;<>()".indexOf(ch) >= 0) {
                int j = i + 1;
                while (j < end && "|&;<>".indexOf(s.charAt(j)) >= 0 && "()".indexOf(ch) < 0) j++;
                String operator = s.substring(i, j);
                fill(colors, i, j, OPERATOR);
                if (operator.indexOf('<') >= 0 || operator.indexOf('>') >= 0) {
                    redirect = true;
                    if (operator.endsWith("&")) {
                        while (j < end && Character.isDigit(s.charAt(j))) fill(colors, j, ++j, NUMBER);
                        redirect = false;
                    }
                } else {
                    commandPosition = ch != ')' || j < end;
                    prefixed = false;
                }
                i = j;
                continue;
            }
            int j = i;
            while (j < end && " |&;<>()'\"$`".indexOf(s.charAt(j)) < 0) {
                if (s.charAt(j) == '\\') j++;
                j++;
            }
            j = Math.min(j, end);
            String word = s.substring(i, j);
            if (j < end && (s.charAt(j) == '>' || s.charAt(j) == '<') && word.matches("\\d")) {
                fill(colors, i, j, NUMBER);
            } else if (redirect) {
                fill(colors, i, j, PATH);
                redirect = false;
            } else if (commandPosition && word.matches("[A-Za-z_]\\w*(\\[[^\\]]*])?\\+?=.*")) {
                int equals = word.indexOf('=');
                fill(colors, i, i + equals, ASSIGNMENT);
                fill(colors, i + equals, i + equals + 1, OPERATOR);
                argument(word.substring(equals + 1), i + equals + 1, colors);
                if (j < end && (s.charAt(j) == '"' || s.charAt(j) == '\'')) {
                    int close = s.indexOf(s.charAt(j), j + 1);
                    int stop = close < 0 ? end : close + 1;
                    fill(colors, j, stop, STRING);
                    j = stop;
                }
            } else if (commandPosition && KEYWORDS.contains(word)) {
                fill(colors, i, j, KEYWORD);
                commandPosition = KEYWORDS_BEFORE_COMMAND.contains(word);
            } else if (word.startsWith("-") && word.length() > 1) {
                int equals = word.indexOf('=');
                fill(colors, i, equals < 0 ? j : i + equals, FLAG);
                if (equals >= 0) {
                    fill(colors, i + equals, i + equals + 1, OPERATOR);
                    argument(word.substring(equals + 1), i + equals + 1, colors);
                }
                if (!prefixed) commandPosition = false;
            } else if (commandPosition) {
                fill(colors, i, j, BUILTINS.contains(word) ? BUILTIN : COMMAND);
                prefixed = PREFIXES.contains(word);
                commandPosition = prefixed;
            } else if (word.equals("in") || word.equals("do") || word.equals("]]")) {
                fill(colors, i, j, KEYWORD);
            } else {
                argument(word, i, colors);
            }
            i = Math.max(j, i + 1);
        }
        mContinuation = open || s.endsWith("\\") || s.endsWith("|") || s.endsWith("&&");
    }

    private static void argument(String word, int at, int[] colors) {
        if (word.matches("-?\\d+(\\.\\d+)*")) {
            fill(colors, at, at + word.length(), NUMBER);
        } else if (word.contains("://")) {
            fill(colors, at, at + word.length(), PATH);
        } else if (word.indexOf('/') >= 0 || word.startsWith("~") || word.equals(".") || word.equals("..")) {
            fill(colors, at, at + word.length(), PATH);
        }
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (c == '\\') i++;
            else if (c == '*' || c == '?') fill(colors, at + i, at + i + 1, KEYWORD);
        }
    }

    private static int variable(String s, int at) {
        int end = s.length();
        int j = at + 1;
        if (j >= end) return j;
        char first = s.charAt(j);
        if (first == '{') {
            int close = s.indexOf('}', j);
            return close < 0 ? end : close + 1;
        }
        if ("?@*#!$-".indexOf(first) >= 0 || Character.isDigit(first)) return j + 1;
        while (j < end && (Character.isLetterOrDigit(s.charAt(j)) || s.charAt(j) == '_')) j++;
        return j;
    }

    private void output(String line, int[] colors) {
        if (line.startsWith("diff --git ") || line.startsWith("@@ ")) mDiff = true;
        if (mDiff && !line.isEmpty()) {
            char first = line.charAt(0);
            if (first == '+' || first == '-') {
                fill(colors, 0, colors.length, first == '+' ? SUCCESS : ERROR);
                return;
            }
            if (first == '@') {
                fill(colors, 0, colors.length, VARIABLE);
                return;
            }
        }
        apply(NUMBERS, line, colors, NUMBER);
        apply(PATHS, line, colors, VARIABLE);
        apply(SUCCESSES, line, colors, SUCCESS);
        apply(WARNINGS, line, colors, STRING);
        apply(ERRORS, line, colors, ERROR);
        apply(URL, line, colors, PATH);
        Matcher apt = APT.matcher(line);
        if (apt.find()) fill(colors, 0, 2, apt.group(1).equals("E") ? ERROR : STRING);
    }

    private static void apply(Pattern pattern, String line, int[] colors, int color) {
        Matcher matcher = pattern.matcher(line);
        while (matcher.find()) fill(colors, matcher.start(), matcher.end(), color);
    }
}
