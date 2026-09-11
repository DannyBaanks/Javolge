package com.dannybaanks.javolge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal dependency-free JSON. Enough to (de)serialize Malbolge snapshots and
 * the CLI's --json report: objects, arrays, numbers (as Long), booleans,
 * strings (rejecting, in parse, is not needed by the snapshot schema but kept
 * for robustness). No Jackson/Gson on this machine, by design.
 */
final class Json {

    private Json() {}

    // ---------------------------------------------------------------- parse

    static Object parse(String text) {
        Parser p = new Parser(text);
        Object v = p.parseValue();
        p.skipWs();
        if (!p.atEnd()) throw new IllegalArgumentException("trailing data at " + p.i);
        return v;
    }

    private static final class Parser {
        final char[] s;
        int i;

        Parser(String text) { this.s = text.toCharArray(); }

        boolean atEnd() { return i >= s.length; }

        void skipWs() {
            while (i < s.length && Character.isWhitespace(s[i])) i++;
        }

        Object parseValue() {
            skipWs();
            if (atEnd()) throw new IllegalArgumentException("unexpected end");
            char ch = s[i];
            switch (ch) {
                case '{': return parseObject();
                case '[': return parseArray();
                case '"': return parseString();
                case 't': expect("true"); return Boolean.TRUE;
                case 'f': expect("false"); return Boolean.FALSE;
                case 'n': expect("null"); return null;
                default:
                    if (ch == '-' || (ch >= '0' && ch <= '9')) return parseNumber();
                    throw new IllegalArgumentException("unexpected char '" + ch + "' at " + i);
            }
        }

        void expect(String word) {
            if (i + word.length() > s.length) throw new IllegalArgumentException("truncated " + word);
            for (int k = 0; k < word.length(); k++) {
                if (s[i + k] != word.charAt(k)) throw new IllegalArgumentException("expected " + word + " at " + i);
            }
            i += word.length();
        }

        Map<String, Object> parseObject() {
            Map<String, Object> m = new LinkedHashMap<>();
            i++; // {
            skipWs();
            if (!atEnd() && s[i] == '}') { i++; return m; }
            while (true) {
                skipWs();
                String key = parseString();
                skipWs();
                if (atEnd() || s[i] != ':') throw new IllegalArgumentException("expected ':' at " + i);
                i++;
                m.put(key, parseValue());
                skipWs();
                if (!atEnd() && s[i] == ',') { i++; continue; }
                if (!atEnd() && s[i] == '}') { i++; break; }
                throw new IllegalArgumentException("expected ',' or '}' at " + i);
            }
            return m;
        }

        List<Object> parseArray() {
            List<Object> a = new ArrayList<>();
            i++; // [
            skipWs();
            if (!atEnd() && s[i] == ']') { i++; return a; }
            while (true) {
                a.add(parseValue());
                skipWs();
                if (!atEnd() && s[i] == ',') { i++; continue; }
                if (!atEnd() && s[i] == ']') { i++; break; }
                throw new IllegalArgumentException("expected ',' or ']' at " + i);
            }
            return a;
        }

        String parseString() {
            if (s[i] != '"') throw new IllegalArgumentException("expected '\"' at " + i);
            i++;
            StringBuilder b = new StringBuilder();
            while (true) {
                if (atEnd()) throw new IllegalArgumentException("unterminated string");
                char ch = s[i++];
                if (ch == '"') break;
                if (ch == '\\') {
                    char esc = s[i++];
                    switch (esc) {
                        case '"':  b.append('"'); break;
                        case '\\': b.append('\\'); break;
                        case 'n':  b.append('\n'); break;
                        case 't':  b.append('\t'); break;
                        case 'r':  b.append('\r'); break;
                        case 'b':  b.append('\b'); break;
                        case 'f':  b.append('\f'); break;
                        case 'u':
                            int cp = 0;
                            for (int k = 0; k < 4; k++) cp = cp * 16 + hex(s[i++]);
                            b.append((char) cp);
                            break;
                        default: throw new IllegalArgumentException("bad escape \\" + esc);
                    }
                } else {
                    b.append(ch);
                }
            }
            return b.toString();
        }

        long parseNumber() {
            int start = i;
            if (s[i] == '-') i++;
            while (i < s.length && s[i] >= '0' && s[i] <= '9') i++;
            // no fractional/exponent in our schema; reject if present
            if (i < s.length && (s[i] == '.' || s[i] == 'e' || s[i] == 'E'))
                throw new IllegalArgumentException("non-integral number at " + start);
            return Long.parseLong(new String(s, start, i - start));
        }
    }

    private static int hex(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        throw new IllegalArgumentException("bad hex " + c);
    }

    // ------------------------------------------------------------- serialize

    static String stringify(Object v) {
        StringBuilder b = new StringBuilder();
        write(b, v);
        return b.toString();
    }

    private static void write(StringBuilder b, Object v) {
        if (v == null) { b.append("null"); return; }
        if (v instanceof String) { writeString(b, (String) v); return; }
        if (v instanceof Boolean || v instanceof Long || v instanceof Integer) {
            b.append(v); return;
        }
        if (v instanceof Map) {
            b.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (!first) b.append(',');
                writeString(b, String.valueOf(e.getKey()));
                b.append(':');
                write(b, e.getValue());
                first = false;
            }
            b.append('}');
            return;
        }
        if (v instanceof Iterable) {
            b.append('[');
            boolean first = true;
            for (Object o : (Iterable<?>) v) {
                if (!first) b.append(',');
                write(b, o);
                first = false;
            }
            b.append(']');
            return;
        }
        if (v instanceof int[]) {
            int[] a = (int[]) v;
            b.append('[');
            for (int k = 0; k < a.length; k++) {
                if (k > 0) b.append(',');
                b.append(a[k]);
            }
            b.append(']');
            return;
        }
        if (v instanceof long[]) {
            long[] a = (long[]) v;
            b.append('[');
            for (int k = 0; k < a.length; k++) {
                if (k > 0) b.append(',');
                b.append(a[k]);
            }
            b.append(']');
            return;
        }
        if (v instanceof int[][]) {
            int[][] a = (int[][]) v;
            b.append('[');
            for (int k = 0; k < a.length; k++) {
                if (k > 0) b.append(',');
                write(b, a[k]);
            }
            b.append(']');
            return;
        }
        throw new IllegalArgumentException("cannot serialize " + v.getClass());
    }

    private static void writeString(StringBuilder b, String s) {
        b.append('"');
        for (int k = 0; k < s.length(); k++) {
            char ch = s.charAt(k);
            switch (ch) {
                case '"':  b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (ch < 0x20) b.append(String.format("\\u%04x", (int) ch));
                    else b.append(ch);
            }
        }
        b.append('"');
    }
}