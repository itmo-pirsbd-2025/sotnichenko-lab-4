package ru.sotnichenko.lab4.routing;

import org.junit.jupiter.api.*;
import ru.sotnichenko.lab4.server.HttpMethod;
import ru.sotnichenko.lab4.server.HttpRequest;
import ru.sotnichenko.lab4.server.HttpResponse;
import ru.sotnichenko.lab4.server.HttpStatus;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты для Router.
 */
@DisplayName("Router Tests")
class RouterTest {

    private Router router;

    @BeforeEach
    void setUp() {
        router = new Router();
    }

    @Nested
    @DisplayName("Базовая маршрутизация")
    class BasicRoutingTests {

        @Test
        @DisplayName("GET маршрут")
        void getRoute() throws Exception {
            router.get("/test", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{\"result\":\"get\"}"));

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/test")
                    .build();

            HttpResponse response = router.route(request).get();
            assertEquals(HttpStatus.OK, response.getStatus());
        }

        @Test
        @DisplayName("POST маршрут")
        void postRoute() throws Exception {
            router.post("/test", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{\"result\":\"post\"}"));

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.POST)
                    .path("/test")
                    .build();

            HttpResponse response = router.route(request).get();
            assertEquals(HttpStatus.OK, response.getStatus());
        }

        @Test
        @DisplayName("PUT маршрут")
        void putRoute() throws Exception {
            router.put("/test", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{\"result\":\"put\"}"));

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.PUT)
                    .path("/test")
                    .build();

            HttpResponse response = router.route(request).get();
            assertEquals(HttpStatus.OK, response.getStatus());
        }

        @Test
        @DisplayName("DELETE маршрут")
        void deleteRoute() throws Exception {
            router.delete("/test", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{\"result\":\"delete\"}"));

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.DELETE)
                    .path("/test")
                    .build();

            HttpResponse response = router.route(request).get();
            assertEquals(HttpStatus.OK, response.getStatus());
        }
    }

    @Nested
    @DisplayName("Path параметры")
    class PathParamsTests {

        @Test
        @DisplayName("Один path параметр")
        void singlePathParam() throws Exception {
            router.get("/users/{id}", (RequestHandler.SyncHandler) req -> {
                String id = req.getPathParam("id");
                return HttpResponse.ok("{\"id\":\"" + id + "\"}");
            });

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/users/123")
                    .build();

            router.route(request).get();
            assertEquals("123", request.getPathParam("id"));
        }

        @Test
        @DisplayName("Несколько path параметров")
        void multiplePathParams() throws Exception {
            router.get("/users/{userId}/posts/{postId}", (RequestHandler.SyncHandler) req -> {
                return HttpResponse.ok("{}");
            });

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/users/42/posts/100")
                    .build();

            router.route(request).get();
            assertEquals("42", request.getPathParam("userId"));
            assertEquals("100", request.getPathParam("postId"));
        }

        @Test
        @DisplayName("Path параметр с разными значениями")
        void pathParamVariousValues() throws Exception {
            router.get("/items/{id}", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{}"));

            // Числовой ID
            HttpRequest request1 = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/items/123")
                    .build();
            router.route(request1).get();
            assertEquals("123", request1.getPathParam("id"));

            // UUID-подобный ID
            HttpRequest request2 = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/items/abc-def-123")
                    .build();
            router.route(request2).get();
            assertEquals("abc-def-123", request2.getPathParam("id"));
        }
    }

    @Nested
    @DisplayName("404 Not Found")
    class NotFoundTests {

        @Test
        @DisplayName("Несуществующий путь")
        void nonExistentPath() throws Exception {
            router.get("/exists", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{}"));

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/not-exists")
                    .build();

            HttpResponse response = router.route(request).get();
            assertEquals(HttpStatus.NOT_FOUND, response.getStatus());
        }

        @Test
        @DisplayName("Кастомный обработчик 404")
        void customNotFoundHandler() throws Exception {
            router.notFound((RequestHandler.SyncHandler) req ->
                    HttpResponse.notFound("Custom 404: " + req.getPath()));

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/unknown")
                    .build();

            HttpResponse response = router.route(request).get();
            assertEquals(HttpStatus.NOT_FOUND, response.getStatus());
            assertTrue(new String(response.getBody()).contains("Custom 404"));
        }
    }

    @Nested
    @DisplayName("405 Method Not Allowed")
    class MethodNotAllowedTests {

        @Test
        @DisplayName("Неподдерживаемый метод")
        void unsupportedMethod() throws Exception {
            router.get("/resource", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{}"));
            router.post("/resource", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{}"));

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.DELETE)
                    .path("/resource")
                    .build();

            HttpResponse response = router.route(request).get();
            assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatus());
            assertTrue(response.getHeader("Allow").contains("GET"));
            assertTrue(response.getHeader("Allow").contains("POST"));
        }
    }

    @Nested
    @DisplayName("Обработка исключений")
    class ExceptionHandlingTests {

        @Test
        @DisplayName("Исключение в обработчике")
        void exceptionInHandler() throws Exception {
            router.get("/error", (RequestHandler.SyncHandler) req -> {
                throw new RuntimeException("Test error");
            });

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/error")
                    .build();

            HttpResponse response = router.route(request).get();
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatus());
        }

        @Test
        @DisplayName("Кастомный обработчик исключений")
        void customExceptionHandler() throws Exception {
            router.exception((req, ex) ->
                    HttpResponse.internalError("Custom error: " + ex.getMessage()));

            router.get("/error", (RequestHandler.SyncHandler) req -> {
                throw new RuntimeException("Oops!");
            });

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/error")
                    .build();

            HttpResponse response = router.route(request).get();
            assertTrue(new String(response.getBody()).contains("Custom error"));
        }
    }

    @Nested
    @DisplayName("Асинхронные обработчики")
    class AsyncHandlerTests {

        @Test
        @DisplayName("Асинхронный обработчик")
        void asyncHandler() throws Exception {
            router.get("/async", (RequestHandler) req ->
                    CompletableFuture.supplyAsync(() -> HttpResponse.ok("{\"async\":true}")));

            HttpRequest request = HttpRequest.builder()
                    .method(HttpMethod.GET)
                    .path("/async")
                    .build();

            HttpResponse response = router.route(request).get();
            assertEquals(HttpStatus.OK, response.getStatus());
        }
    }

    @Nested
    @DisplayName("Информация о маршрутах")
    class RouteInfoTests {

        @Test
        @DisplayName("Количество маршрутов")
        void routeCount() {
            assertEquals(0, router.getRouteCount());

            router.get("/a", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{}"));
            router.post("/b", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{}"));
            router.put("/c", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{}"));

            assertEquals(3, router.getRouteCount());
        }

        @Test
        @DisplayName("Список маршрутов")
        void routeList() {
            router.get("/users", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{}"));
            router.post("/users", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{}"));

            var routes = router.getRoutes();
            assertEquals(2, routes.size());
            assertEquals(HttpMethod.GET, routes.get(0).getMethod());
            assertEquals("/users", routes.get(0).getPathPattern());
        }
    }
}
