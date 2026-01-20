package ru.sotnichenko.lab4.routing;

import ru.sotnichenko.lab4.server.HttpRequest;
import ru.sotnichenko.lab4.server.HttpResponse;

import java.util.concurrent.CompletableFuture;

/** Обработчик HTTP-запросов (синхронный или асинхронный). */
@FunctionalInterface
public interface RequestHandler {

    CompletableFuture<HttpResponse> handle(HttpRequest request);

    /** Создаёт асинхронную обёртку для синхронного обработчика. */
    static RequestHandler sync(SyncHandler handler) {
        return request -> {
            try {
                HttpResponse response = handler.handle(request);
                return CompletableFuture.completedFuture(response);
            } catch (Exception e) {
                CompletableFuture<HttpResponse> future = new CompletableFuture<>();
                future.completeExceptionally(e);
                return future;
            }
        };
    }

    /** Синхронный обработчик запросов. */
    @FunctionalInterface
    interface SyncHandler {
        HttpResponse handle(HttpRequest request) throws Exception;
    }
}
