package ru.sotnichenko.lab4.server;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** HTTP-ответ со статусом, заголовками и телом. */
public class HttpResponse {

    private static final String HTTP_VERSION = "HTTP/1.1";
    private static final String CRLF = "\r\n";

    private HttpStatus status;
    private final Map<String, String> headers;
    private byte[] body;

    public HttpResponse() {
        this.status = HttpStatus.OK;
        this.headers = new HashMap<>();
        this.body = new byte[0];
        setHeader("Server", "AsyncHttpServer/1.0");
        setHeader("Connection", "keep-alive");
    }

    public HttpResponse(HttpStatus status) {
        this();
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }
    public HttpResponse setStatus(HttpStatus status) { this.status = status; return this; }
    public Map<String, String> getHeaders() { return headers; }
    public String getHeader(String name) { return headers.get(name); }
    public HttpResponse setHeader(String name, String value) { headers.put(name, value); return this; }
    public byte[] getBody() { return body; }

    public HttpResponse setBody(byte[] body) {
        this.body = body != null ? body : new byte[0];
        setHeader("Content-Length", String.valueOf(this.body.length));
        return this;
    }

    public HttpResponse setBody(String body) {
        return setBody(body != null ? body.getBytes(StandardCharsets.UTF_8) : null);
    }

    public HttpResponse json(String json) {
        setHeader("Content-Type", "application/json; charset=utf-8");
        return setBody(json);
    }

    public HttpResponse text(String text) {
        setHeader("Content-Type", "text/plain; charset=utf-8");
        return setBody(text);
    }

    public HttpResponse html(String html) {
        setHeader("Content-Type", "text/html; charset=utf-8");
        return setBody(html);
    }

    /** Формирует HTTP-ответ как байтовый массив. */
    public byte[] toBytes() {
        StringBuilder sb = new StringBuilder();
        sb.append(HTTP_VERSION).append(" ").append(status.getStatusLine()).append(CRLF);

        for (Map.Entry<String, String> header : headers.entrySet()) {
            sb.append(header.getKey()).append(": ").append(header.getValue()).append(CRLF);
        }
        sb.append(CRLF);

        byte[] headerBytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        byte[] result = new byte[headerBytes.length + body.length];
        System.arraycopy(headerBytes, 0, result, 0, headerBytes.length);
        System.arraycopy(body, 0, result, headerBytes.length, body.length);

        return result;
    }

    @Override
    public String toString() {
        return "HttpResponse{status=" + status + ", headers=" + headers.size() + ", bodyLength=" + body.length + '}';
    }

    // Фабричные методы
    public static HttpResponse ok(String json) { return new HttpResponse(HttpStatus.OK).json(json); }
    public static HttpResponse ok() { return new HttpResponse(HttpStatus.OK); }
    public static HttpResponse created(String json) { return new HttpResponse(HttpStatus.CREATED).json(json); }
    public static HttpResponse noContent() { return new HttpResponse(HttpStatus.NO_CONTENT); }

    public static HttpResponse badRequest(String message) {
        return new HttpResponse(HttpStatus.BAD_REQUEST).json("{\"error\":\"" + escapeJson(message) + "\"}");
    }

    public static HttpResponse notFound(String message) {
        return new HttpResponse(HttpStatus.NOT_FOUND).json("{\"error\":\"" + escapeJson(message) + "\"}");
    }

    public static HttpResponse methodNotAllowed(String allowedMethods) {
        return new HttpResponse(HttpStatus.METHOD_NOT_ALLOWED)
                .setHeader("Allow", allowedMethods)
                .json("{\"error\":\"Method not allowed\",\"allowed\":\"" + allowedMethods + "\"}");
    }

    public static HttpResponse internalError(String message) {
        return new HttpResponse(HttpStatus.INTERNAL_SERVER_ERROR).json("{\"error\":\"" + escapeJson(message) + "\"}");
    }

    public static HttpResponse serviceUnavailable(String message) {
        return new HttpResponse(HttpStatus.SERVICE_UNAVAILABLE).json("{\"error\":\"" + escapeJson(message) + "\"}");
    }

    private static String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
}
