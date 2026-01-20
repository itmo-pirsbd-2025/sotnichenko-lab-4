package ru.sotnichenko.lab4;

import ru.sotnichenko.lab4.config.ServerConfig;
import ru.sotnichenko.lab4.handler.EchoHandler;
import ru.sotnichenko.lab4.handler.HealthHandler;
import ru.sotnichenko.lab4.handler.MetricsHandler;
import ru.sotnichenko.lab4.routing.Router;
import ru.sotnichenko.lab4.server.AsyncHttpServer;
import ru.sotnichenko.lab4.server.HttpResponse;

/**
 * Точка входа для асинхронного HTTP-сервера.
 */
public class Main {

    public static void main(String[] args) {
        // Загружаем конфигурацию
        ServerConfig config = new ServerConfig()
                .loadFromResource("server.properties")
                .loadFromEnv();

        // Если порт передан как аргумент командной строки
        if (args.length > 0) {
            try {
                config.port(Integer.parseInt(args[0]));
            } catch (NumberFormatException e) {
                System.err.println("Invalid port: " + args[0]);
                System.exit(1);
            }
        }

        // Создаём роутер и регистрируем обработчики
        Router router = createRouter();

        // Создаём и запускаем сервер
        AsyncHttpServer server = new AsyncHttpServer(config, router);

        // Регистрируем обработчик метрик (нужен доступ к metrics сервера)
        router.get("/metrics", MetricsHandler.sync(server.getMetrics()));

        // Graceful shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down...");
            server.stop();
        }));

        try {
            server.start();
            System.out.println("Available endpoints:");
            System.out.println("  GET  /health  - Server health status");
            System.out.println("  GET  /metrics - Server metrics");
            System.out.println("  GET  /echo    - Echo request info");
            System.out.println("  POST /echo    - Echo request with body");
            System.out.println("\nPress Ctrl+C to stop");

            // Держим main thread активным
            Thread.currentThread().join();
        } catch (Exception e) {
            System.err.println("Failed to start server: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    /**
     * Создаёт и настраивает роутер с базовыми обработчиками.
     */
    private static Router createRouter() {
        Router router = new Router();

        // Health check endpoint
        router.get("/health", HealthHandler.sync());

        // Echo endpoint (GET и POST)
        router.get("/echo", EchoHandler.sync());
        router.post("/echo", EchoHandler.sync());

        // Echo с path-параметром
        router.get("/echo/{id}", EchoHandler.sync());

        // Корневой путь
        router.get("/", (ru.sotnichenko.lab4.routing.RequestHandler.SyncHandler) request -> {
            String json = "{\"name\":\"AsyncHttpServer\",\"version\":\"1.0.0\",\"status\":\"running\"}";
            return HttpResponse.ok(json);
        });

        // Обработка ошибок
        router.exception((request, error) -> {
            System.err.println("Error processing request " + request.getPath() + ": " + error.getMessage());
            return HttpResponse.internalError(error.getMessage());
        });

        return router;
    }
}
