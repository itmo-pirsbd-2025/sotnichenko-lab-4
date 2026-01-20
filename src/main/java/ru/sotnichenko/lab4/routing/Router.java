package ru.sotnichenko.lab4.routing;

import ru.sotnichenko.lab4.server.HttpMethod;
import ru.sotnichenko.lab4.server.HttpRequest;
import ru.sotnichenko.lab4.server.HttpResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/** Маршрутизатор HTTP-запросов. */
public class Router {

    private final List<Route> routes;
    private RequestHandler notFoundHandler;
    private ExceptionHandler exceptionHandler;

    public Router() {
        this.routes = new ArrayList<>();
        this.notFoundHandler = RequestHandler.sync(req ->
                HttpResponse.notFound("Route not found: " + req.getPath()));
        this.exceptionHandler = (req, ex) ->
                HttpResponse.internalError("Internal server error: " + ex.getMessage());
    }

    /** Регистрирует GET маршрут. */
    public Router get(String path, RequestHandler handler) {
        return addRoute(HttpMethod.GET, path, handler);
    }

    public Router get(String path, RequestHandler.SyncHandler handler) {
        return addRoute(HttpMethod.GET, path, RequestHandler.sync(handler));
    }

    /** Регистрирует POST маршрут. */
    public Router post(String path, RequestHandler handler) {
        return addRoute(HttpMethod.POST, path, handler);
    }

    public Router post(String path, RequestHandler.SyncHandler handler) {
        return addRoute(HttpMethod.POST, path, RequestHandler.sync(handler));
    }

    /** Регистрирует PUT маршрут. */
    public Router put(String path, RequestHandler handler) {
        return addRoute(HttpMethod.PUT, path, handler);
    }

    public Router put(String path, RequestHandler.SyncHandler handler) {
        return addRoute(HttpMethod.PUT, path, RequestHandler.sync(handler));
    }

    /** Регистрирует DELETE маршрут. */
    public Router delete(String path, RequestHandler handler) {
        return addRoute(HttpMethod.DELETE, path, handler);
    }

    public Router delete(String path, RequestHandler.SyncHandler handler) {
        return addRoute(HttpMethod.DELETE, path, RequestHandler.sync(handler));
    }

    /** Регистрирует PATCH маршрут. */
    public Router patch(String path, RequestHandler handler) {
        return addRoute(HttpMethod.PATCH, path, handler);
    }

    public Router patch(String path, RequestHandler.SyncHandler handler) {
        return addRoute(HttpMethod.PATCH, path, RequestHandler.sync(handler));
    }

    public Router addRoute(HttpMethod method, String path, RequestHandler handler) {
        routes.add(new Route(method, path, handler));
        return this;
    }

    /** Устанавливает обработчик 404. */
    public Router notFound(RequestHandler handler) {
        this.notFoundHandler = handler;
        return this;
    }

    public Router notFound(RequestHandler.SyncHandler handler) {
        this.notFoundHandler = RequestHandler.sync(handler);
        return this;
    }

    /** Устанавливает обработчик исключений. */
    public Router exception(ExceptionHandler handler) {
        this.exceptionHandler = handler;
        return this;
    }

    /** Маршрутизирует запрос к обработчику. */
    public CompletableFuture<HttpResponse> route(HttpRequest request) {
        Optional<Route> matchingRoute = routes.stream()
                .filter(route -> route.matches(request))
                .findFirst();

        if (matchingRoute.isPresent()) {
            Route route = matchingRoute.get();
            route.applyPathParams(request);

            try {
                return route.getHandler().handle(request)
                        .exceptionally(ex -> exceptionHandler.handle(request, ex));
            } catch (Exception e) {
                return CompletableFuture.completedFuture(
                        exceptionHandler.handle(request, e));
            }
        }

        List<HttpMethod> allowedMethods = routes.stream()
                .filter(route -> route.matchesPath(request.getPath()))
                .map(Route::getMethod)
                .collect(Collectors.toList());

        if (!allowedMethods.isEmpty()) {
            String allowed = allowedMethods.stream()
                    .map(HttpMethod::name)
                    .collect(Collectors.joining(", "));
            return CompletableFuture.completedFuture(
                    HttpResponse.methodNotAllowed(allowed));
        }

        try {
            return notFoundHandler.handle(request);
        } catch (Exception e) {
            return CompletableFuture.completedFuture(
                    exceptionHandler.handle(request, e));
        }
    }

    public List<Route> getRoutes() {
        return new ArrayList<>(routes);
    }

    public int getRouteCount() {
        return routes.size();
    }

    /** Обработчик исключений. */
    @FunctionalInterface
    public interface ExceptionHandler {
        HttpResponse handle(HttpRequest request, Throwable exception);
    }
}
