package ru.sotnichenko.lab4.json;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты для JsonParser.
 */
@DisplayName("JSON Parser Tests")
class JsonParserTest {

    private JsonParser parser;

    @BeforeEach
    void setUp() {
        parser = new JsonParser();
    }

    @Nested
    @DisplayName("Парсинг примитивов")
    class PrimitiveTests {

        @Test
        @DisplayName("Парсинг строки")
        void parseString() throws JsonParser.JsonParseException {
            Object result = parser.parse("\"hello world\"");
            assertEquals("hello world", result);
        }

        @Test
        @DisplayName("Парсинг целого числа")
        void parseInteger() throws JsonParser.JsonParseException {
            Object result = parser.parse("42");
            assertEquals(42, result);
        }

        @Test
        @DisplayName("Парсинг отрицательного числа")
        void parseNegativeInteger() throws JsonParser.JsonParseException {
            Object result = parser.parse("-123");
            assertEquals(-123, result);
        }

        @Test
        @DisplayName("Парсинг дробного числа")
        void parseDouble() throws JsonParser.JsonParseException {
            Object result = parser.parse("3.14159");
            assertEquals(3.14159, result);
        }

        @Test
        @DisplayName("Парсинг числа с экспонентой")
        void parseExponent() throws JsonParser.JsonParseException {
            Object result = parser.parse("1.5e10");
            assertEquals(1.5e10, result);
        }

        @Test
        @DisplayName("Парсинг true")
        void parseTrue() throws JsonParser.JsonParseException {
            Object result = parser.parse("true");
            assertEquals(true, result);
        }

        @Test
        @DisplayName("Парсинг false")
        void parseFalse() throws JsonParser.JsonParseException {
            Object result = parser.parse("false");
            assertEquals(false, result);
        }

        @Test
        @DisplayName("Парсинг null")
        void parseNull() throws JsonParser.JsonParseException {
            Object result = parser.parse("null");
            assertNull(result);
        }
    }

    @Nested
    @DisplayName("Парсинг объектов")
    class ObjectTests {

        @Test
        @DisplayName("Пустой объект")
        void parseEmptyObject() throws JsonParser.JsonParseException {
            Map<String, Object> result = parser.parseObject("{}");
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("Простой объект")
        void parseSimpleObject() throws JsonParser.JsonParseException {
            Map<String, Object> result = parser.parseObject("{\"name\":\"John\",\"age\":30}");
            assertEquals("John", result.get("name"));
            assertEquals(30, result.get("age"));
        }

        @Test
        @DisplayName("Вложенный объект")
        void parseNestedObject() throws JsonParser.JsonParseException {
            String json = "{\"user\":{\"name\":\"John\",\"address\":{\"city\":\"NYC\"}}}";
            Map<String, Object> result = parser.parseObject(json);

            @SuppressWarnings("unchecked")
            Map<String, Object> user = (Map<String, Object>) result.get("user");
            assertEquals("John", user.get("name"));

            @SuppressWarnings("unchecked")
            Map<String, Object> address = (Map<String, Object>) user.get("address");
            assertEquals("NYC", address.get("city"));
        }

        @Test
        @DisplayName("Объект со всеми типами значений")
        void parseObjectWithAllTypes() throws JsonParser.JsonParseException {
            String json = "{\"str\":\"hello\",\"num\":42,\"dbl\":3.14,\"bool\":true,\"nil\":null}";
            Map<String, Object> result = parser.parseObject(json);

            assertEquals("hello", result.get("str"));
            assertEquals(42, result.get("num"));
            assertEquals(3.14, result.get("dbl"));
            assertEquals(true, result.get("bool"));
            assertNull(result.get("nil"));
        }
    }

    @Nested
    @DisplayName("Парсинг массивов")
    class ArrayTests {

        @Test
        @DisplayName("Пустой массив")
        void parseEmptyArray() throws JsonParser.JsonParseException {
            List<Object> result = parser.parseArray("[]");
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("Массив чисел")
        void parseNumberArray() throws JsonParser.JsonParseException {
            List<Object> result = parser.parseArray("[1, 2, 3, 4, 5]");
            assertEquals(5, result.size());
            assertEquals(1, result.get(0));
            assertEquals(5, result.get(4));
        }

        @Test
        @DisplayName("Массив строк")
        void parseStringArray() throws JsonParser.JsonParseException {
            List<Object> result = parser.parseArray("[\"a\", \"b\", \"c\"]");
            assertEquals(3, result.size());
            assertEquals("a", result.get(0));
            assertEquals("c", result.get(2));
        }

        @Test
        @DisplayName("Массив объектов")
        void parseObjectArray() throws JsonParser.JsonParseException {
            String json = "[{\"id\":1},{\"id\":2}]";
            List<Object> result = parser.parseArray(json);

            assertEquals(2, result.size());

            @SuppressWarnings("unchecked")
            Map<String, Object> first = (Map<String, Object>) result.get(0);
            assertEquals(1, first.get("id"));
        }

        @Test
        @DisplayName("Вложенные массивы")
        void parseNestedArrays() throws JsonParser.JsonParseException {
            List<Object> result = parser.parseArray("[[1,2],[3,4]]");
            assertEquals(2, result.size());

            @SuppressWarnings("unchecked")
            List<Object> first = (List<Object>) result.get(0);
            assertEquals(1, first.get(0));
            assertEquals(2, first.get(1));
        }
    }

    @Nested
    @DisplayName("Escape-последовательности")
    class EscapeTests {

        @Test
        @DisplayName("Escape кавычек")
        void parseEscapedQuotes() throws JsonParser.JsonParseException {
            Object result = parser.parse("\"say \\\"hello\\\"\"");
            assertEquals("say \"hello\"", result);
        }

        @Test
        @DisplayName("Escape обратного слеша")
        void parseEscapedBackslash() throws JsonParser.JsonParseException {
            Object result = parser.parse("\"path\\\\to\\\\file\"");
            assertEquals("path\\to\\file", result);
        }

        @Test
        @DisplayName("Escape специальных символов")
        void parseEscapedSpecialChars() throws JsonParser.JsonParseException {
            Object result = parser.parse("\"line1\\nline2\\ttab\"");
            assertEquals("line1\nline2\ttab", result);
        }

        @Test
        @DisplayName("Unicode escape")
        void parseUnicodeEscape() throws JsonParser.JsonParseException {
            Object result = parser.parse("\"\\u0041\\u0042\\u0043\"");
            assertEquals("ABC", result);
        }
    }

    @Nested
    @DisplayName("Обработка ошибок")
    class ErrorTests {

        @Test
        @DisplayName("Пустой ввод")
        void parseEmptyInput() {
            assertThrows(JsonParser.JsonParseException.class, () -> parser.parse(""));
        }

        @Test
        @DisplayName("Null ввод")
        void parseNullInput() {
            assertThrows(JsonParser.JsonParseException.class, () -> parser.parse(null));
        }

        @Test
        @DisplayName("Незакрытый объект")
        void parseUnclosedObject() {
            assertThrows(JsonParser.JsonParseException.class, () -> parser.parse("{\"key\":\"value\""));
        }

        @Test
        @DisplayName("Незакрытый массив")
        void parseUnclosedArray() {
            assertThrows(JsonParser.JsonParseException.class, () -> parser.parse("[1, 2, 3"));
        }

        @Test
        @DisplayName("Незакрытая строка")
        void parseUnclosedString() {
            assertThrows(JsonParser.JsonParseException.class, () -> parser.parse("\"hello"));
        }

        @Test
        @DisplayName("Неверный JSON")
        void parseInvalidJson() {
            assertThrows(JsonParser.JsonParseException.class, () -> parser.parse("invalid"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"{key:value}", "{'key':'value'}", "{\"key\":}"})
        @DisplayName("Некорректный синтаксис")
        void parseInvalidSyntax(String json) {
            assertThrows(JsonParser.JsonParseException.class, () -> parser.parse(json));
        }
    }

    @Nested
    @DisplayName("Пробелы и форматирование")
    class WhitespaceTests {

        @Test
        @DisplayName("JSON с пробелами")
        void parseWithSpaces() throws JsonParser.JsonParseException {
            String json = "{ \"key\" : \"value\" }";
            Map<String, Object> result = parser.parseObject(json);
            assertEquals("value", result.get("key"));
        }

        @Test
        @DisplayName("JSON с переносами строк")
        void parseWithNewlines() throws JsonParser.JsonParseException {
            String json = "{\n  \"key\": \"value\"\n}";
            Map<String, Object> result = parser.parseObject(json);
            assertEquals("value", result.get("key"));
        }

        @Test
        @DisplayName("JSON с табуляцией")
        void parseWithTabs() throws JsonParser.JsonParseException {
            String json = "{\t\"key\":\t\"value\"\t}";
            Map<String, Object> result = parser.parseObject(json);
            assertEquals("value", result.get("key"));
        }
    }
}
