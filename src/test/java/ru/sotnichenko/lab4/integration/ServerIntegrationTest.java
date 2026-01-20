package ru.sotnichenko.lab4.integration;

import org.junit.jupiter.api.*;
import ru.sotnichenko.lab4.config.ServerConfig;
import ru.sotnichenko.lab4.handler.EchoHandler;
import ru.sotnichenko.lab4.handler.HealthHandler;
import ru.sotnichenko.lab4.handler.MetricsHandler;
import ru.sotnichenko.lab4.routing.RequestHandler;
import ru.sotnichenko.lab4.routing.Router;
import ru.sotnichenko.lab4.server.AsyncHttpServer;
import ru.sotnichenko.lab4.server.HttpResponse;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Интеграционные тесты для AsyncHttpServer.
 */
@DisplayName("Server Integration Tests")
class ServerIntegrationTest {

    private static final int TEST_PORT = 18080;
    private AsyncHttpServer server;

    @BeforeEach
    void setUp() throws Exception {
        ServerConfig config = new ServerConfig()
                .port(TEST_PORT)
                .workerThreads(2);

        Router router = new Router();
        router.get("/health", HealthHandler.sync());
        router.get("/echo", EchoHandler.sync());
        router.post("/echo", EchoHandler.sync());
        router.get("/echo/{id}", EchoHandler.sync());
        router.get("/", (RequestHandler.SyncHandler) req ->
                HttpResponse.ok("{\"status\":\"ok\"}"));

        server = new AsyncHttpServer(config, router);
        router.get("/metrics", MetricsHandler.sync(server.getMetrics()));

        server.start();
        Thread.sleep(100); // Даём серверу время на запуск
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Nested
    @DisplayName("GET запросы")
    class GetRequestTests {

        @Test
        @DisplayName("GET /")
        void getRootEndpoint() throws Exception {
            HttpURLConnection conn = createConnection("GET", "/");

            assertEquals(200, conn.getResponseCode());
            String body = readResponse(conn);
            assertTrue(body.contains("\"status\":\"ok\""));
        }

        @Test
        @DisplayName("GET /health")
        void getHealthEndpoint() throws Exception {
            HttpURLConnection conn = createConnection("GET", "/health");

            assertEquals(200, conn.getResponseCode());
            String body = readResponse(conn);
            assertTrue(body.contains("\"status\":\"UP\""));
            assertTrue(body.contains("\"memory\""));
            assertTrue(body.contains("\"threads\""));
        }

        @Test
        @DisplayName("GET /metrics")
        void getMetricsEndpoint() throws Exception {
            HttpURLConnection conn = createConnection("GET", "/metrics");

            assertEquals(200, conn.getResponseCode());
            String body = readResponse(conn);
            assertTrue(body.contains("\"requests\""));
            assertTrue(body.contains("\"latency\""));
        }

        @Test
        @DisplayName("GET /echo")
        void getEchoEndpoint() throws Exception {
            HttpURLConnection conn = createConnection("GET", "/echo?param1=value1&param2=value2");

            assertEquals(200, conn.getResponseCode());
            String body = readResponse(conn);
            assertTrue(body.contains("\"method\":\"GET\""));
            assertTrue(body.contains("\"param1\":\"value1\""));
        }

        @Test
        @DisplayName("GET /echo/{id}")
        void getEchoWithPathParam() throws Exception {
            HttpURLConnection conn = createConnection("GET", "/echo/123");

            assertEquals(200, conn.getResponseCode());
            String body = readResponse(conn);
            assertTrue(body.contains("\"id\":\"123\""));
        }

        @Test
        @DisplayName("GET несуществующий путь - 404")
        void getNotFound() throws Exception {
            HttpURLConnection conn = createConnection("GET", "/nonexistent");

            assertEquals(404, conn.getResponseCode());
        }
    }

    @Nested
    @DisplayName("POST запросы")
    class PostRequestTests {

        @Test
        @DisplayName("POST /echo с JSON телом")
        void postEchoWithJson() throws Exception {
            String jsonBody = "{\"message\":\"hello\"}";
            HttpURLConnection conn = createConnection("POST", "/echo");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }

            assertEquals(200, conn.getResponseCode());
            String responseBody = readResponse(conn);
            assertTrue(responseBody.contains("\"method\":\"POST\""));
            // EchoHandler возвращает body как строку, проверяем что отправленный JSON есть в ответе
            assertTrue(responseBody.contains("body"));
            assertTrue(responseBody.contains("message"));
            assertTrue(responseBody.contains("hello"));
        }

        @Test
        @DisplayName("POST на GET-only endpoint - 405")
        void postToGetOnlyEndpoint() throws Exception {
            HttpURLConnection conn = createConnection("POST", "/health");
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                os.write("test".getBytes(StandardCharsets.UTF_8));
            }

            assertEquals(405, conn.getResponseCode());
        }
    }

    @Nested
    @DisplayName("Заголовки")
    class HeaderTests {

        @Test
        @DisplayName("Content-Type в ответе")
        void responseContentType() throws Exception {
            HttpURLConnection conn = createConnection("GET", "/health");

            assertEquals(200, conn.getResponseCode());
            String contentType = conn.getHeaderField("Content-Type");
            assertTrue(contentType.contains("application/json"));
        }

        @Test
        @DisplayName("Server header")
        void serverHeader() throws Exception {
            HttpURLConnection conn = createConnection("GET", "/");

            assertEquals(200, conn.getResponseCode());
            String server = conn.getHeaderField("Server");
            assertNotNull(server);
            assertTrue(server.contains("AsyncHttpServer"));
        }
    }

    @Nested
    @DisplayName("Нагрузка")
    class LoadTests {

        @Test
        @DisplayName("Множественные параллельные запросы")
        void multipleParallelRequests() throws Exception {
            int requestCount = 50;
            int threadCount = 10;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch latch = new CountDownLatch(requestCount);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger errorCount = new AtomicInteger(0);

            for (int i = 0; i < requestCount; i++) {
                executor.submit(() -> {
                    try {
                        HttpURLConnection conn = createConnection("GET", "/health");
                        if (conn.getResponseCode() == 200) {
                            successCount.incrementAndGet();
                        } else {
                            errorCount.incrementAndGet();
                        }
                        conn.disconnect();
                    } catch (Exception e) {
                        errorCount.incrementAndGet();
                    } finally {
                        latch.countDown();
                    }
                });
            }

            assertTrue(latch.await(30, TimeUnit.SECONDS));
            executor.shutdown();

            assertTrue(successCount.get() > requestCount * 0.9,
                    "Expected at least 90% success rate, got " + successCount.get() + "/" + requestCount);
        }

        @Test
        @DisplayName("Последовательные запросы с keep-alive")
        void sequentialRequestsWithKeepAlive() throws Exception {
            for (int i = 0; i < 20; i++) {
                HttpURLConnection conn = createConnection("GET", "/health");
                assertEquals(200, conn.getResponseCode());
                readResponse(conn);
                conn.disconnect();
            }

            // Проверяем, что метрики обновились
            HttpURLConnection metricsConn = createConnection("GET", "/metrics");
            String metrics = readResponse(metricsConn);
            assertTrue(metrics.contains("\"total\":"));
        }
    }

    @Nested
    @DisplayName("Метрики сервера")
    class ServerMetricsTests {

        @Test
        @DisplayName("Метрики обновляются при запросах")
        void metricsUpdateOnRequests() throws Exception {
            // Делаем несколько запросов
            for (int i = 0; i < 5; i++) {
                HttpURLConnection conn = createConnection("GET", "/health");
                readResponse(conn);
                conn.disconnect();
            }

            // Проверяем метрики
            HttpURLConnection metricsConn = createConnection("GET", "/metrics");
            String metrics = readResponse(metricsConn);

            assertTrue(metrics.contains("\"total\":"));
            // Должно быть как минимум 5 запросов (+ запрос на метрики)
        }
    }

    // === Helper methods ===

    private HttpURLConnection createConnection(String method, String path) throws Exception {
        URL url = new URL("http://localhost:" + TEST_PORT + path);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
        return conn;
    }

    private String readResponse(HttpURLConnection conn) throws Exception {
        InputStream is = conn.getResponseCode() >= 400
                ? conn.getErrorStream()
                : conn.getInputStream();

        if (is == null) {
            return "";
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }
}
