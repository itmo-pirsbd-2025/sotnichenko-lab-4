package ru.sotnichenko.lab4.profiling;

import ru.sotnichenko.lab4.config.ServerConfig;
import ru.sotnichenko.lab4.handler.EchoHandler;
import ru.sotnichenko.lab4.handler.HealthHandler;
import ru.sotnichenko.lab4.handler.MetricsHandler;
import ru.sotnichenko.lab4.routing.RequestHandler;
import ru.sotnichenko.lab4.routing.Router;
import ru.sotnichenko.lab4.server.AsyncHttpServer;
import ru.sotnichenko.lab4.server.HttpResponse;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Утилита для профилирования сервера.
 * Генерирует нагрузку для анализа с помощью async-profiler или VisualVM.
 */
public class ProfilingRunner {

    private static final int DEFAULT_PORT = 8080;
    private static final int DEFAULT_THREADS = 10;
    private static final int DEFAULT_REQUESTS = 10000;
    private static final int DEFAULT_WARMUP = 1000;

    public static void main(String[] args) throws Exception {
        int port = getArg(args, "--port", DEFAULT_PORT);
        int threads = getArg(args, "--threads", DEFAULT_THREADS);
        int requests = getArg(args, "--requests", DEFAULT_REQUESTS);
        int warmup = getArg(args, "--warmup", DEFAULT_WARMUP);
        String mode = getArg(args, "--mode", "server");

        if ("server".equals(mode)) {
            runServer(port);
        } else if ("load".equals(mode)) {
            runLoadTest(port, threads, requests, warmup);
        } else if ("both".equals(mode)) {
            // Запускаем сервер в отдельном потоке
            Thread serverThread = new Thread(() -> {
                try {
                    runServer(port);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
            serverThread.setDaemon(true);
            serverThread.start();

            Thread.sleep(1000); // Даём серверу время на запуск

            runLoadTest(port, threads, requests, warmup);
        } else {
            printUsage();
        }
    }

    /**
     * Запускает сервер для профилирования.
     */
    private static void runServer(int port) throws Exception {
        System.out.println("=== Starting Server for Profiling ===");
        System.out.println("Port: " + port);
        System.out.println("Attach profiler (async-profiler, VisualVM) and press Enter to start accepting requests...");

        ServerConfig config = new ServerConfig()
                .port(port)
                .workerThreads(Runtime.getRuntime().availableProcessors());

        Router router = createRouter();
        AsyncHttpServer server = new AsyncHttpServer(config, router);
        router.get("/metrics", MetricsHandler.sync(server.getMetrics()));

        server.start();

        System.out.println("Server started. Press Enter to stop.");

        // Ждём ввода для остановки
        new BufferedReader(new InputStreamReader(System.in)).readLine();

        server.stop();
        System.out.println("Server stopped.");
    }

    /**
     * Запускает нагрузочный тест.
     */
    private static void runLoadTest(int port, int threads, int totalRequests, int warmupRequests) throws Exception {
        System.out.println("\n=== Load Test Configuration ===");
        System.out.println("Target: http://localhost:" + port);
        System.out.println("Threads: " + threads);
        System.out.println("Total requests: " + totalRequests);
        System.out.println("Warmup requests: " + warmupRequests);

        String baseUrl = "http://localhost:" + port;

        // Warmup
        System.out.println("\n--- Warmup phase ---");
        runRequests(baseUrl, 2, warmupRequests, false);

        // Основной тест - GET /health
        System.out.println("\n--- Testing GET /health ---");
        runRequests(baseUrl + "/health", threads, totalRequests, true);

        // Тест GET /echo с параметрами
        System.out.println("\n--- Testing GET /echo?param=value ---");
        runRequests(baseUrl + "/echo?param=test&count=100", threads, totalRequests, true);

        // Тест POST /echo
        System.out.println("\n--- Testing POST /echo ---");
        runPostRequests(baseUrl + "/echo", threads, totalRequests, "{\"test\":\"data\",\"count\":123}");

        System.out.println("\n=== Load Test Complete ===");
    }

    /**
     * Выполняет GET запросы.
     */
    private static void runRequests(String urlStr, int threads, int totalRequests, boolean printStats) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(totalRequests);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        AtomicLong totalTime = new AtomicLong(0);

        long startTime = System.currentTimeMillis();

        for (int i = 0; i < totalRequests; i++) {
            executor.submit(() -> {
                long reqStart = System.nanoTime();
                try {
                    URL url = new URL(urlStr);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setConnectTimeout(5000);
                    conn.setReadTimeout(5000);

                    int code = conn.getResponseCode();
                    if (code == 200) {
                        // Читаем ответ
                        try (BufferedReader reader = new BufferedReader(
                                new InputStreamReader(conn.getInputStream()))) {
                            while (reader.readLine() != null) {
                                // consume
                            }
                        }
                        successCount.incrementAndGet();
                    } else {
                        errorCount.incrementAndGet();
                    }
                    conn.disconnect();
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                } finally {
                    totalTime.addAndGet(System.nanoTime() - reqStart);
                    latch.countDown();
                }
            });
        }

        latch.await(60, TimeUnit.SECONDS);
        executor.shutdown();

        long elapsed = System.currentTimeMillis() - startTime;

        if (printStats) {
            printStats(totalRequests, successCount.get(), errorCount.get(), elapsed, totalTime.get());
        }
    }

    /**
     * Выполняет POST запросы.
     */
    private static void runPostRequests(String urlStr, int threads, int totalRequests, String body) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(totalRequests);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        AtomicLong totalTime = new AtomicLong(0);
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);

        long startTime = System.currentTimeMillis();

        for (int i = 0; i < totalRequests; i++) {
            executor.submit(() -> {
                long reqStart = System.nanoTime();
                try {
                    URL url = new URL(urlStr);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setRequestProperty("Content-Type", "application/json");
                    conn.setConnectTimeout(5000);
                    conn.setReadTimeout(5000);
                    conn.setDoOutput(true);

                    try (OutputStream os = conn.getOutputStream()) {
                        os.write(bodyBytes);
                    }

                    int code = conn.getResponseCode();
                    if (code == 200) {
                        try (BufferedReader reader = new BufferedReader(
                                new InputStreamReader(conn.getInputStream()))) {
                            while (reader.readLine() != null) {
                                // consume
                            }
                        }
                        successCount.incrementAndGet();
                    } else {
                        errorCount.incrementAndGet();
                    }
                    conn.disconnect();
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                } finally {
                    totalTime.addAndGet(System.nanoTime() - reqStart);
                    latch.countDown();
                }
            });
        }

        latch.await(60, TimeUnit.SECONDS);
        executor.shutdown();

        long elapsed = System.currentTimeMillis() - startTime;
        printStats(totalRequests, successCount.get(), errorCount.get(), elapsed, totalTime.get());
    }

    /**
     * Печатает статистику.
     */
    private static void printStats(int total, int success, int errors, long elapsedMs, long totalTimeNanos) {
        double rps = total * 1000.0 / elapsedMs;
        double avgLatencyMs = totalTimeNanos / 1_000_000.0 / total;
        double successRate = success * 100.0 / total;

        System.out.printf("  Requests:     %d total, %d success, %d errors%n", total, success, errors);
        System.out.printf("  Success rate: %.2f%%%n", successRate);
        System.out.printf("  Duration:     %d ms%n", elapsedMs);
        System.out.printf("  Throughput:   %.2f req/sec%n", rps);
        System.out.printf("  Avg latency:  %.3f ms%n", avgLatencyMs);
    }

    /**
     * Создаёт роутер с обработчиками.
     */
    private static Router createRouter() {
        Router router = new Router();
        router.get("/health", HealthHandler.sync());
        router.get("/echo", EchoHandler.sync());
        router.post("/echo", EchoHandler.sync());
        router.get("/echo/{id}", EchoHandler.sync());
        router.get("/", (RequestHandler.SyncHandler) req ->
                HttpResponse.ok("{\"status\":\"ok\"}"));
        return router;
    }

    /**
     * Получает аргумент командной строки.
     */
    private static int getArg(String[] args, String name, int defaultValue) {
        for (int i = 0; i < args.length - 1; i++) {
            if (name.equals(args[i])) {
                try {
                    return Integer.parseInt(args[i + 1]);
                } catch (NumberFormatException e) {
                    return defaultValue;
                }
            }
        }
        return defaultValue;
    }

    private static String getArg(String[] args, String name, String defaultValue) {
        for (int i = 0; i < args.length - 1; i++) {
            if (name.equals(args[i])) {
                return args[i + 1];
            }
        }
        return defaultValue;
    }

    private static void printUsage() {
        System.out.println("Usage: ProfilingRunner [options]");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  --mode <server|load|both>  Mode of operation (default: server)");
        System.out.println("  --port <port>              Server port (default: 8080)");
        System.out.println("  --threads <count>          Number of load threads (default: 10)");
        System.out.println("  --requests <count>         Total requests to send (default: 10000)");
        System.out.println("  --warmup <count>           Warmup requests (default: 1000)");
        System.out.println();
        System.out.println("Examples:");
        System.out.println("  ProfilingRunner --mode server --port 8080");
        System.out.println("  ProfilingRunner --mode load --port 8080 --threads 20 --requests 50000");
        System.out.println("  ProfilingRunner --mode both --port 8080 --threads 10 --requests 10000");
    }
}
