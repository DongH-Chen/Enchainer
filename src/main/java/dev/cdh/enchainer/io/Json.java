package dev.cdh.enchainer.io;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tiny dependency-free JSON reader/writer used for project files. */
public final class Json {

    private Json() {
    }

    public static Object parse(String text) {
        if (text == null) throw new IllegalArgumentException("JSON input is missing.");
        Parser parser = new Parser(text);
        Object value = parser.parseValue();
        parser.skipWhitespace();
        if (!parser.atEnd()) throw new IllegalArgumentException("Unexpected trailing JSON content at position " + parser.position() + ".");
        return value;
    }

    public static String stringify(Object value, boolean pretty) {
        StringBuilder out = new StringBuilder(256);
        write(out, value, pretty, 0);
        return out.toString();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> object(Object value) {
        if (value instanceof Map<?, ?> map) return (Map<String, Object>) map;
        throw new IllegalArgumentException("Expected a JSON object.");
    }

    @SuppressWarnings("unchecked")
    public static List<Object> array(Object value) {
        if (value instanceof List<?> list) return (List<Object>) list;
        throw new IllegalArgumentException("Expected a JSON array.");
    }

    public static String string(Map<String, Object> map, String key, String fallback) {
        Object v = map.get(key);
        return v instanceof String s ? s : fallback;
    }

    public static double number(Map<String, Object> map, String key, double fallback) {
        Object v = map.get(key);
        return v instanceof Number n ? n.doubleValue() : fallback;
    }

    public static long integer(Map<String, Object> map, String key, long fallback) {
        Object v = map.get(key);
        return v instanceof Number n ? n.longValue() : fallback;
    }

    public static boolean bool(Map<String, Object> map, String key, boolean fallback) {
        Object v = map.get(key);
        return v instanceof Boolean b ? b : fallback;
    }

    private static void write(StringBuilder out, Object value, boolean pretty, int depth) {
        switch (value) {
            case null -> out.append("null");
            case String s -> writeString(out, s);
            case Boolean b -> out.append(b);
            case Number n -> {
                if (n instanceof Double d) {
                    if (d.isNaN() || d.isInfinite()) out.append("null");
                    else out.append(d);
                } else {
                    out.append(n);
                }
            }
            case Map<?, ?> map -> {
                out.append('{');
                boolean first = true;
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    if (!first) out.append(',');
                    first = false;
                    if (pretty) {
                        out.append('\n');
                        indent(out, depth + 1);
                    }
                    writeString(out, String.valueOf(e.getKey()));
                    out.append(pretty ? ": " : ":");
                    write(out, e.getValue(), pretty, depth + 1);
                }
                if (pretty && !map.isEmpty()) {
                    out.append('\n');
                    indent(out, depth);
                }
                out.append('}');
            }
            case Iterable<?> iterable -> {
                out.append('[');
                boolean first = true;
                for (Object item : iterable) {
                    if (!first) out.append(',');
                    first = false;
                    if (pretty) {
                        out.append('\n');
                        indent(out, depth + 1);
                    }
                    write(out, item, pretty, depth + 1);
                }
                if (pretty && !(value instanceof List<?> l && l.isEmpty())) {
                    out.append('\n');
                    indent(out, depth);
                }
                out.append(']');
            }
            default -> writeString(out, String.valueOf(value));
        }
    }

    private static void indent(StringBuilder out, int depth) {
        out.repeat("  ", Math.max(0, depth));
    }

    private static void writeString(StringBuilder out, String s) {
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                    else out.append(c);
                }
            }
        }
        out.append('"');
    }

    private static final class Parser {
        private final String text;
        private int pos;

        Parser(String text) {
            this.text = text;
        }

        int position() {
            return pos;
        }

        boolean atEnd() {
            return pos >= text.length();
        }

        void skipWhitespace() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
        }

        Object parseValue() {
            skipWhitespace();
            if (pos >= text.length()) throw error("Unexpected end of JSON input.");
            char c = text.charAt(pos);
            return switch (c) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> parseLiteral("true", Boolean.TRUE);
                case 'f' -> parseLiteral("false", Boolean.FALSE);
                case 'n' -> parseLiteral("null", null);
                default -> parseNumber();
            };
        }

        private Object parseLiteral(String literal, Object value) {
            if (!text.startsWith(literal, pos)) throw error("Invalid JSON literal.");
            pos += literal.length();
            return value;
        }

        private Map<String, Object> parseObject() {
            LinkedHashMap<String, Object> map = new LinkedHashMap<>();
            pos++; // {
            skipWhitespace();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                if (!peek('"')) throw error("Expected a string key in JSON object.");
                String key = parseString();
                skipWhitespace();
                if (!peek(':')) throw error("Expected ':' after JSON object key.");
                pos++;
                map.put(key, parseValue());
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                    continue;
                }
                if (peek('}')) {
                    pos++;
                    return map;
                }
                throw error("Expected ',' or '}' in JSON object.");
            }
        }

        private List<Object> parseArray() {
            ArrayList<Object> list = new ArrayList<>();
            pos++; // [
            skipWhitespace();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                    continue;
                }
                if (peek(']')) {
                    pos++;
                    return list;
                }
                throw error("Expected ',' or ']' in JSON array.");
            }
        }

        private String parseString() {
            pos++; // opening quote
            StringBuilder b = new StringBuilder();
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') return b.toString();
                if (c == '\\') {
                    if (pos >= text.length()) throw error("Unterminated escape sequence.");
                    char e = text.charAt(pos++);
                    switch (e) {
                        case '"' -> b.append('"');
                        case '\\' -> b.append('\\');
                        case '/' -> b.append('/');
                        case 'b' -> b.append('\b');
                        case 'f' -> b.append('\f');
                        case 'n' -> b.append('\n');
                        case 'r' -> b.append('\r');
                        case 't' -> b.append('\t');
                        case 'u' -> {
                            if (pos + 4 > text.length()) throw error("Incomplete unicode escape.");
                            try {
                                b.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                            } catch (NumberFormatException ex) {
                                throw error("Invalid unicode escape.");
                            }
                            pos += 4;
                        }
                        default -> throw error("Invalid escape sequence.");
                    }
                } else {
                    b.append(c);
                }
            }
            throw error("Unterminated JSON string.");
        }

        private Object parseNumber() {
            int start = pos;
            if (peek('-')) pos++;
            while (pos < text.length() && Character.isDigit(text.charAt(pos))) pos++;
            boolean fractional = false;
            if (peek('.')) {
                fractional = true;
                do pos++;
                while (pos < text.length() && Character.isDigit(text.charAt(pos)));
            }
            if (peek('e') || peek('E')) {
                fractional = true;
                pos++;
                if (peek('+') || peek('-')) pos++;
                while (pos < text.length() && Character.isDigit(text.charAt(pos))) pos++;
            }
            String token = text.substring(start, pos);
            if (token.isEmpty() || "-".equals(token)) throw error("Invalid JSON number.");
            try {
                if (fractional) return Double.parseDouble(token);
                return Long.parseLong(token);
            } catch (NumberFormatException ex) {
                throw error("Invalid JSON number: " + token);
            }
        }

        private boolean peek(char c) {
            return pos < text.length() && text.charAt(pos) == c;
        }

        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException(message + " (at position " + pos + ")");
        }
    }
}
