package ru.sotnichenko.lab4.json;

import java.util.Collection;
import java.util.Map;

/** Построитель JSON без внешних зависимостей. */
public class JsonBuilder {

    private final StringBuilder sb;
    private boolean first = true;
    private final boolean isArray;

    public JsonBuilder() {
        this.sb = new StringBuilder();
        this.isArray = false;
        sb.append("{");
    }

    public JsonBuilder(boolean isArray) {
        this.sb = new StringBuilder();
        this.isArray = isArray;
        sb.append(isArray ? "[" : "{");
    }

    public JsonBuilder put(String key, String value) {
        addKey(key);
        if (value == null) {
            sb.append("null");
        } else {
            sb.append("\"").append(escape(value)).append("\"");
        }
        return this;
    }

    public JsonBuilder put(String key, int value) {
        addKey(key);
        sb.append(value);
        return this;
    }

    public JsonBuilder put(String key, long value) {
        addKey(key);
        sb.append(value);
        return this;
    }

    public JsonBuilder put(String key, double value) {
        addKey(key);
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            sb.append("null");
        } else {
            sb.append(value);
        }
        return this;
    }

    public JsonBuilder put(String key, boolean value) {
        addKey(key);
        sb.append(value);
        return this;
    }

    public JsonBuilder putNull(String key) {
        addKey(key);
        sb.append("null");
        return this;
    }

    public JsonBuilder put(String key, JsonBuilder nested) {
        addKey(key);
        sb.append(nested.build());
        return this;
    }

    public JsonBuilder put(String key, Object value) {
        if (value == null) {
            return putNull(key);
        } else if (value instanceof String) {
            return put(key, (String) value);
        } else if (value instanceof Integer) {
            return put(key, ((Integer) value).intValue());
        } else if (value instanceof Long) {
            return put(key, ((Long) value).longValue());
        } else if (value instanceof Double) {
            return put(key, ((Double) value).doubleValue());
        } else if (value instanceof Float) {
            return put(key, ((Float) value).doubleValue());
        } else if (value instanceof Boolean) {
            return put(key, ((Boolean) value).booleanValue());
        } else if (value instanceof JsonBuilder) {
            return put(key, (JsonBuilder) value);
        } else if (value instanceof Map) {
            return put(key, fromMap((Map<?, ?>) value));
        } else if (value instanceof Collection) {
            return put(key, fromCollection((Collection<?>) value));
        } else if (value.getClass().isArray()) {
            return put(key, fromArray((Object[]) value));
        } else {
            return put(key, value.toString());
        }
    }

    public JsonBuilder add(String value) {
        if (!isArray) throw new IllegalStateException("Cannot add element to object, use put()");
        addComma();
        if (value == null) {
            sb.append("null");
        } else {
            sb.append("\"").append(escape(value)).append("\"");
        }
        return this;
    }

    public JsonBuilder add(Number value) {
        if (!isArray) throw new IllegalStateException("Cannot add element to object, use put()");
        addComma();
        sb.append(value == null ? "null" : value);
        return this;
    }

    public JsonBuilder add(boolean value) {
        if (!isArray) throw new IllegalStateException("Cannot add element to object, use put()");
        addComma();
        sb.append(value);
        return this;
    }

    public JsonBuilder add(JsonBuilder nested) {
        if (!isArray) throw new IllegalStateException("Cannot add element to object, use put()");
        addComma();
        sb.append(nested.build());
        return this;
    }

    public JsonBuilder add(Object value) {
        if (!isArray) throw new IllegalStateException("Cannot add element to object, use put()");
        addComma();
        appendValue(value);
        return this;
    }

    private void appendValue(Object value) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof String) {
            sb.append("\"").append(escape((String) value)).append("\"");
        } else if (value instanceof Number || value instanceof Boolean) {
            sb.append(value);
        } else if (value instanceof JsonBuilder) {
            sb.append(((JsonBuilder) value).build());
        } else if (value instanceof Map) {
            sb.append(fromMap((Map<?, ?>) value).build());
        } else if (value instanceof Collection) {
            sb.append(fromCollection((Collection<?>) value).build());
        } else {
            sb.append("\"").append(escape(value.toString())).append("\"");
        }
    }

    public String build() {
        return sb.toString() + (isArray ? "]" : "}");
    }

    @Override
    public String toString() {
        return build();
    }

    private void addKey(String key) {
        if (isArray) throw new IllegalStateException("Cannot put key-value to array, use add()");
        addComma();
        sb.append("\"").append(escape(key)).append("\":");
    }

    private void addComma() {
        if (!first) sb.append(",");
        first = false;
    }

    /** Экранирует специальные символы для JSON. */
    public static String escape(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < ' ') {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    public static JsonBuilder object() { return new JsonBuilder(false); }
    public static JsonBuilder array() { return new JsonBuilder(true); }

    public static JsonBuilder fromMap(Map<?, ?> map) {
        JsonBuilder builder = object();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            builder.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return builder;
    }

    public static JsonBuilder fromCollection(Collection<?> collection) {
        JsonBuilder builder = array();
        for (Object item : collection) builder.add(item);
        return builder;
    }

    public static JsonBuilder fromArray(Object[] array) {
        JsonBuilder builder = array();
        for (Object item : array) builder.add(item);
        return builder;
    }
}
