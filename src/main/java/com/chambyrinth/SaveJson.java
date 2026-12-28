package com.chambyrinth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** JSON syntax only. Save schemas are handled separately by SaveCodec. */
final class SaveJson {
    private final String text;
    private int pos;
    private SaveJson(String text) { this.text = text; }

    static Object parse(String text) {
        var parser = new SaveJson(text);
        Object result = parser.value(0);
        parser.space();
        if (parser.pos != text.length()) throw parser.invalid();
        return result;
    }

    static String write(Object value) {
        var out = new StringBuilder();
        append(out, value, 0);
        return out.toString();
    }

    private static void append(StringBuilder out, Object value, int depth) {
        if (depth > 128) throw new IllegalArgumentException("JSON too deep");
        switch (value) {
            case null -> out.append("null");
            case Boolean b -> out.append(b);
            case Number n -> {
                if (!Double.isFinite(n.doubleValue())) throw new IllegalArgumentException("Non-finite number");
                out.append(n);
            }
            case String s -> {
                out.append('"');
                for (int i = 0; i < s.length(); i++) {
                    char c = s.charAt(i);
                    switch (c) {
                        case '"', '\\' -> out.append('\\').append(c);
                        case '\n' -> out.append("\\n");
                        case '\r' -> out.append("\\r");
                        case '\t' -> out.append("\\t");
                        case '\b' -> out.append("\\b");
                        case '\f' -> out.append("\\f");
                        default -> {
                            if (c < 32 || Character.isSurrogate(c)) out.append("\\u%04x".formatted((int)c));
                            else out.append(c);
                        }
                    }
                }
                out.append('"');
            }
            case Map<?,?> map -> {
                out.append('{');
                boolean first = true;
                for (var entry : map.entrySet()) {
                    if (!(entry.getKey() instanceof String key)) throw new IllegalArgumentException("Expected string key");
                    if (!first) out.append(',');
                    append(out, key, depth+1);
                    out.append(':');
                    append(out, entry.getValue(), depth+1);
                    first = false;
                }
                out.append('}');
            }
            case Iterable<?> items -> {
                out.append('[');
                boolean first = true;
                for (Object item : items) {
                    if (!first) out.append(',');
                    append(out, item, depth+1);
                    first = false;
                }
                out.append(']');
            }
            default -> throw new IllegalArgumentException("Unsupported JSON value");
        }
    }

    private IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid JSON at " + pos); }
    private void space() {
        while (pos < text.length() && " \r\n\t".indexOf(text.charAt(pos)) >= 0) pos++;
    }
    private boolean take(char c) {
        if (pos >= text.length() || text.charAt(pos) != c) return false;
        pos++;
        return true;
    }

    private Object value(int depth) {
        space();
        if (depth > 128 || pos >= text.length()) throw invalid();
        if (take('{')) {
            var map = new LinkedHashMap<String,Object>();
            space();
            if (take('}')) return map;
            do {
                space();
                String key = string();
                space();
                if (!take(':') || map.containsKey(key)) throw invalid();
                map.put(key, value(depth+1));
                space();
            } while (take(','));
            if (!take('}')) throw invalid();
            return map;
        }
        if (take('[')) {
            var list = new ArrayList<>();
            space();
            if (take(']')) return list;
            do {
                list.add(value(depth+1));
                space();
            } while (take(','));
            if (!take(']')) throw invalid();
            return list;
        }
        if (text.charAt(pos) == '"') return string();
        if (text.startsWith("null", pos)) { pos+=4; return null; }
        if (text.startsWith("true", pos)) { pos+=4; return true; }
        if (text.startsWith("false", pos)) { pos+=5; return false; }
        int start = pos;
        take('-');
        if (!take('0')) digits();
        boolean decimal = take('.');
        if (decimal) digits();
        if (take('e') || take('E')) {
            decimal = true;
            if (!take('+')) take('-');
            digits();
        }
        String token = text.substring(start, pos);
        if (!decimal) return Long.parseLong(token);
        double d = Double.parseDouble(token);
        if (!Double.isFinite(d)) throw invalid();
        return d;
    }

    private void digits() {
        int start = pos;
        while (pos < text.length() && text.charAt(pos) >= '0' && text.charAt(pos) <= '9') pos++;
        if (pos == start) throw invalid();
    }

    private String string() {
        if (!take('"')) throw invalid();
        var result = new StringBuilder();
        while (pos < text.length()) {
            char c = text.charAt(pos++);
            if (c == '"') return result.toString();
            if (c < 32) throw invalid();
            if (c == '\\') {
                if (pos == text.length()) throw invalid();
                c = switch (text.charAt(pos++)) {
                    case '"', '/', '\\' -> text.charAt(pos-1);
                    case 'n' -> '\n';
                    case 't' -> '\t';
                    case 'r' -> '\r';
                    case 'b' -> '\b';
                    case 'f' -> '\f';
                    case 'u' -> {
                        int code = 0;
                        for (int i=0; i<4; i++) {
                            if (pos == text.length()) throw invalid();
                            char hex = text.charAt(pos++);
                            int digit = Character.digit(hex, 16);
                            if (hex > 127 || digit < 0) throw invalid();
                            code = code*16 + digit;
                        }
                        yield (char)code;
                    }
                    default -> throw invalid();
                };
            }
            result.append(c);
        }
        throw invalid();
    }
}
