package ru.sotnichenko.lab4.json;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** JSON-парсер без внешних зависимостей. */
public class JsonParser {

    private String json;
    private int pos;

    /** Парсит JSON в Map или List. */
    public Object parse(String json) throws JsonParseException {
        if (json == null || json.trim().isEmpty()) {
            throw new JsonParseException("Empty JSON input");
        }
        this.json = json.trim();
        this.pos = 0;
        Object result = parseValue();
        skipWhitespace();
        if (pos < this.json.length()) {
            throw new JsonParseException("Unexpected characters after JSON value at position " + pos);
        }
        return result;
    }

    /** Парсит JSON как объект. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> parseObject(String json) throws JsonParseException {
        Object result = parse(json);
        if (result instanceof Map) {
            return (Map<String, Object>) result;
        }
        throw new JsonParseException("JSON is not an object");
    }

    /** Парсит JSON как массив. */
    @SuppressWarnings("unchecked")
    public List<Object> parseArray(String json) throws JsonParseException {
        Object result = parse(json);
        if (result instanceof List) {
            return (List<Object>) result;
        }
        throw new JsonParseException("JSON is not an array");
    }

    private Object parseValue() throws JsonParseException {
        skipWhitespace();
        if (pos >= json.length()) {
            throw new JsonParseException("Unexpected end of input");
        }

        char c = json.charAt(pos);
        switch (c) {
            case '{': return parseJsonObject();
            case '[': return parseJsonArray();
            case '"': return parseString();
            case 't':
            case 'f': return parseBoolean();
            case 'n': return parseNull();
            default:
                if (c == '-' || Character.isDigit(c)) {
                    return parseNumber();
                }
                throw new JsonParseException("Unexpected character '" + c + "' at position " + pos);
        }
    }

    private Map<String, Object> parseJsonObject() throws JsonParseException {
        Map<String, Object> map = new HashMap<>();
        pos++;
        skipWhitespace();

        if (pos < json.length() && json.charAt(pos) == '}') {
            pos++;
            return map;
        }

        while (true) {
            skipWhitespace();

            if (pos >= json.length() || json.charAt(pos) != '"') {
                throw new JsonParseException("Expected '\"' at position " + pos);
            }
            String key = parseString();

            skipWhitespace();

            if (pos >= json.length() || json.charAt(pos) != ':') {
                throw new JsonParseException("Expected ':' at position " + pos);
            }
            pos++;

            Object value = parseValue();
            map.put(key, value);

            skipWhitespace();

            if (pos >= json.length()) {
                throw new JsonParseException("Unexpected end of input in object");
            }

            char c = json.charAt(pos);
            if (c == '}') {
                pos++;
                break;
            } else if (c == ',') {
                pos++;
            } else {
                throw new JsonParseException("Expected ',' or '}' at position " + pos);
            }
        }

        return map;
    }

    private List<Object> parseJsonArray() throws JsonParseException {
        List<Object> list = new ArrayList<>();
        pos++;
        skipWhitespace();

        if (pos < json.length() && json.charAt(pos) == ']') {
            pos++;
            return list;
        }

        while (true) {
            Object value = parseValue();
            list.add(value);

            skipWhitespace();

            if (pos >= json.length()) {
                throw new JsonParseException("Unexpected end of input in array");
            }

            char c = json.charAt(pos);
            if (c == ']') {
                pos++;
                break;
            } else if (c == ',') {
                pos++;
            } else {
                throw new JsonParseException("Expected ',' or ']' at position " + pos);
            }
        }

        return list;
    }

    private String parseString() throws JsonParseException {
        pos++;
        StringBuilder sb = new StringBuilder();

        while (pos < json.length()) {
            char c = json.charAt(pos);
            if (c == '"') {
                pos++;
                return sb.toString();
            } else if (c == '\\') {
                pos++;
                if (pos >= json.length()) {
                    throw new JsonParseException("Unexpected end of input in string escape");
                }
                char escaped = json.charAt(pos);
                switch (escaped) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (pos + 4 >= json.length()) {
                            throw new JsonParseException("Invalid unicode escape at position " + pos);
                        }
                        String hex = json.substring(pos + 1, pos + 5);
                        try {
                            int codePoint = Integer.parseInt(hex, 16);
                            sb.append((char) codePoint);
                            pos += 4;
                        } catch (NumberFormatException e) {
                            throw new JsonParseException("Invalid unicode escape: \\u" + hex);
                        }
                        break;
                    default:
                        throw new JsonParseException("Invalid escape character: \\" + escaped);
                }
                pos++;
            } else {
                sb.append(c);
                pos++;
            }
        }

        throw new JsonParseException("Unterminated string");
    }

    private Number parseNumber() throws JsonParseException {
        int start = pos;
        boolean isDouble = false;

        if (pos < json.length() && json.charAt(pos) == '-') pos++;

        if (pos < json.length() && json.charAt(pos) == '0') {
            pos++;
        } else {
            while (pos < json.length() && Character.isDigit(json.charAt(pos))) pos++;
        }

        if (pos < json.length() && json.charAt(pos) == '.') {
            isDouble = true;
            pos++;
            while (pos < json.length() && Character.isDigit(json.charAt(pos))) pos++;
        }

        if (pos < json.length() && (json.charAt(pos) == 'e' || json.charAt(pos) == 'E')) {
            isDouble = true;
            pos++;
            if (pos < json.length() && (json.charAt(pos) == '+' || json.charAt(pos) == '-')) pos++;
            while (pos < json.length() && Character.isDigit(json.charAt(pos))) pos++;
        }

        String numStr = json.substring(start, pos);
        try {
            if (isDouble) {
                return Double.parseDouble(numStr);
            } else {
                long value = Long.parseLong(numStr);
                if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) {
                    return (int) value;
                }
                return value;
            }
        } catch (NumberFormatException e) {
            throw new JsonParseException("Invalid number: " + numStr);
        }
    }

    private Boolean parseBoolean() throws JsonParseException {
        if (json.startsWith("true", pos)) {
            pos += 4;
            return true;
        } else if (json.startsWith("false", pos)) {
            pos += 5;
            return false;
        }
        throw new JsonParseException("Invalid boolean at position " + pos);
    }

    private Object parseNull() throws JsonParseException {
        if (json.startsWith("null", pos)) {
            pos += 4;
            return null;
        }
        throw new JsonParseException("Invalid null at position " + pos);
    }

    private void skipWhitespace() {
        while (pos < json.length() && Character.isWhitespace(json.charAt(pos))) pos++;
    }

    /** Исключение парсинга JSON. */
    public static class JsonParseException extends Exception {
        public JsonParseException(String message) {
            super(message);
        }
    }
}
