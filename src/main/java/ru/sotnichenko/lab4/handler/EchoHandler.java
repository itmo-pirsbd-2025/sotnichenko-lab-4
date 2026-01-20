package ru.sotnichenko.lab4.handler;

import ru.sotnichenko.lab4.json.JsonBuilder;
import ru.sotnichenko.lab4.routing.RequestHandler;
import ru.sotnichenko.lab4.server.HttpRequest;
import ru.sotnichenko.lab4.server.HttpResponse;

import java.util.concurrent.CompletableFuture;

/** Обработчик /echo - эхо-эндпоинт для тестирования. */
public class EchoHandler implements RequestHandler {

    @Override
    public CompletableFuture<HttpResponse> handle(HttpRequest request) {
        JsonBuilder headersJson = JsonBuilder.object();
        request.getHeaders().forEach(headersJson::put);

        JsonBuilder queryParamsJson = JsonBuilder.object();
        request.getQueryParams().forEach(queryParamsJson::put);

        JsonBuilder pathParamsJson = JsonBuilder.object();
        request.getPathParams().forEach(pathParamsJson::put);

        String json = JsonBuilder.object()
                .put("method", request.getMethod().name())
                .put("path", request.getPath())
                .put("rawPath", request.getRawPath())
                .put("httpVersion", request.getHttpVersion())
                .put("headers", headersJson)
                .put("queryParams", queryParamsJson)
                .put("pathParams", pathParamsJson)
                .put("body", request.getBodyAsString())
                .put("contentLength", request.getContentLength())
                .put("contentType", request.getContentType())
                .put("timestamp", System.currentTimeMillis())
                .build();

        return CompletableFuture.completedFuture(HttpResponse.ok(json));
    }

    public static RequestHandler.SyncHandler sync() {
        return request -> {
            JsonBuilder headersJson = JsonBuilder.object();
            request.getHeaders().forEach(headersJson::put);

            JsonBuilder queryParamsJson = JsonBuilder.object();
            request.getQueryParams().forEach(queryParamsJson::put);

            JsonBuilder pathParamsJson = JsonBuilder.object();
            request.getPathParams().forEach(pathParamsJson::put);

            String json = JsonBuilder.object()
                    .put("method", request.getMethod().name())
                    .put("path", request.getPath())
                    .put("rawPath", request.getRawPath())
                    .put("httpVersion", request.getHttpVersion())
                    .put("headers", headersJson)
                    .put("queryParams", queryParamsJson)
                    .put("pathParams", pathParamsJson)
                    .put("body", request.getBodyAsString())
                    .put("contentLength", request.getContentLength())
                    .put("contentType", request.getContentType())
                    .put("timestamp", System.currentTimeMillis())
                    .build();

            return HttpResponse.ok(json);
        };
    }
}
