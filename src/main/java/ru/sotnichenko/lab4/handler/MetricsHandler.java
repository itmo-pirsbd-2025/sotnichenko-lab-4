package ru.sotnichenko.lab4.handler;

import ru.sotnichenko.lab4.metrics.ServerMetrics;
import ru.sotnichenko.lab4.routing.RequestHandler;
import ru.sotnichenko.lab4.server.HttpRequest;
import ru.sotnichenko.lab4.server.HttpResponse;

import java.util.concurrent.CompletableFuture;

/** Обработчик /metrics - метрики сервера. */
public class MetricsHandler implements RequestHandler {

    private final ServerMetrics metrics;

    public MetricsHandler(ServerMetrics metrics) { this.metrics = metrics; }

    @Override
    public CompletableFuture<HttpResponse> handle(HttpRequest request) {
        return CompletableFuture.completedFuture(HttpResponse.ok(metrics.toJson()));
    }

    public static RequestHandler.SyncHandler sync(ServerMetrics metrics) {
        return request -> HttpResponse.ok(metrics.toJson());
    }
}
