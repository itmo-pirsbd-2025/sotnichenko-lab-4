package ru.sotnichenko.lab4.server;

import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты для HttpRequestParser.
 */
@DisplayName("HTTP Request Parser Tests")
class HttpRequestParserTest {

    private HttpRequestParser parser;

    @BeforeEach
    void setUp() {
        parser = new HttpRequestParser();
    }

    @Nested
    @DisplayName("Базовый парсинг")
    class BasicParsingTests {

        @Test
        @DisplayName("Простой GET запрос")
        void parseSimpleGetRequest() {
            String raw = "GET /path HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.isComplete());
            HttpRequest request = result.getRequest();
            assertEquals(HttpMethod.GET, request.getMethod());
            assertEquals("/path", request.getPath());
            assertEquals("HTTP/1.1", request.getHttpVersion());
            assertEquals("localhost", request.getHeader("host"));
        }

        @Test
        @DisplayName("POST запрос с телом")
        void parsePostRequestWithBody() {
            String body = "{\"name\":\"test\"}";
            String raw = "POST /api/data HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "Content-Type: application/json\r\n" +
                    "Content-Length: " + body.length() + "\r\n" +
                    "\r\n" +
                    body;

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.isComplete());
            HttpRequest request = result.getRequest();
            assertEquals(HttpMethod.POST, request.getMethod());
            assertEquals("/api/data", request.getPath());
            assertEquals(body, request.getBodyAsString());
            assertTrue(request.isJson());
        }

        @Test
        @DisplayName("Запрос с query параметрами")
        void parseRequestWithQueryParams() {
            String raw = "GET /search?q=test&page=1&limit=10 HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.isComplete());
            HttpRequest request = result.getRequest();
            assertEquals("/search", request.getPath());
            assertEquals("test", request.getQueryParam("q"));
            assertEquals("1", request.getQueryParam("page"));
            assertEquals("10", request.getQueryParam("limit"));
        }

        @Test
        @DisplayName("URL-encoded параметры")
        void parseUrlEncodedParams() {
            String raw = "GET /search?q=hello%20world HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.isComplete());
            HttpRequest request = result.getRequest();
            assertEquals("hello world", request.getQueryParam("q"));
        }
    }

    @Nested
    @DisplayName("Все HTTP методы")
    class HttpMethodTests {

        @Test
        @DisplayName("PUT запрос")
        void parsePutRequest() {
            String raw = "PUT /resource/1 HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);
            assertTrue(result.isComplete());
            assertEquals(HttpMethod.PUT, result.getRequest().getMethod());
        }

        @Test
        @DisplayName("DELETE запрос")
        void parseDeleteRequest() {
            String raw = "DELETE /resource/1 HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);
            assertTrue(result.isComplete());
            assertEquals(HttpMethod.DELETE, result.getRequest().getMethod());
        }

        @Test
        @DisplayName("PATCH запрос")
        void parsePatchRequest() {
            String raw = "PATCH /resource/1 HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);
            assertTrue(result.isComplete());
            assertEquals(HttpMethod.PATCH, result.getRequest().getMethod());
        }

        @Test
        @DisplayName("HEAD запрос")
        void parseHeadRequest() {
            String raw = "HEAD /resource HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);
            assertTrue(result.isComplete());
            assertEquals(HttpMethod.HEAD, result.getRequest().getMethod());
        }

        @Test
        @DisplayName("OPTIONS запрос")
        void parseOptionsRequest() {
            String raw = "OPTIONS /resource HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);
            assertTrue(result.isComplete());
            assertEquals(HttpMethod.OPTIONS, result.getRequest().getMethod());
        }
    }

    @Nested
    @DisplayName("Заголовки")
    class HeaderTests {

        @Test
        @DisplayName("Множественные заголовки")
        void parseMultipleHeaders() {
            String raw = "GET / HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "User-Agent: Test/1.0\r\n" +
                    "Accept: application/json\r\n" +
                    "Accept-Language: en-US\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.isComplete());
            HttpRequest request = result.getRequest();
            assertEquals("localhost", request.getHeader("host"));
            assertEquals("Test/1.0", request.getHeader("user-agent"));
            assertEquals("application/json", request.getHeader("accept"));
            assertEquals("en-US", request.getHeader("accept-language"));
        }

        @Test
        @DisplayName("Регистронезависимость заголовков")
        void parseCaseInsensitiveHeaders() {
            String raw = "GET / HTTP/1.1\r\n" +
                    "CONTENT-TYPE: application/json\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.isComplete());
            HttpRequest request = result.getRequest();
            assertEquals("application/json", request.getHeader("content-type"));
            assertEquals("application/json", request.getHeader("Content-Type"));
            assertEquals("application/json", request.getContentType());
        }
    }

    @Nested
    @DisplayName("Неполные запросы")
    class IncompleteRequestTests {

        @Test
        @DisplayName("Неполные заголовки")
        void parseIncompleteHeaders() {
            String raw = "GET / HTTP/1.1\r\n" +
                    "Host: localhost\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertFalse(result.isComplete());
            assertTrue(result.isNeedMoreData());
        }

        @Test
        @DisplayName("Неполное тело")
        void parseIncompleteBody() {
            String raw = "POST / HTTP/1.1\r\n" +
                    "Content-Length: 100\r\n" +
                    "\r\n" +
                    "partial";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertFalse(result.isComplete());
            assertTrue(result.isNeedMoreData());
        }
    }

    @Nested
    @DisplayName("Ошибки парсинга")
    class ErrorTests {

        @Test
        @DisplayName("Неизвестный HTTP метод")
        void parseUnknownMethod() {
            String raw = "INVALID / HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.hasError());
            assertTrue(result.getError().contains("Unknown HTTP method"));
        }

        @Test
        @DisplayName("Некорректная request line")
        void parseInvalidRequestLine() {
            String raw = "GET HTTP/1.1\r\n" +
                    "Host: localhost\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.hasError());
        }

        @Test
        @DisplayName("Некорректный Content-Length")
        void parseInvalidContentLength() {
            String raw = "POST / HTTP/1.1\r\n" +
                    "Content-Length: invalid\r\n" +
                    "\r\n";

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.hasError());
            assertTrue(result.getError().contains("Content-Length"));
        }
    }

    @Nested
    @DisplayName("Bytes consumed")
    class BytesConsumedTests {

        @Test
        @DisplayName("Правильный подсчёт байтов")
        void correctBytesConsumed() {
            String body = "test body";
            String raw = "POST / HTTP/1.1\r\n" +
                    "Content-Length: " + body.length() + "\r\n" +
                    "\r\n" +
                    body;

            HttpRequestParser.ParseResult result = parser.parse(raw);

            assertTrue(result.isComplete());
            assertEquals(raw.length(), result.getBytesConsumed());
        }
    }
}
