package ru.sotnichenko.lab4.server;

/**
 * HTTP статус-коды ответа.
 */
public enum HttpStatus {
    // 2xx Success
    OK(200, "OK"),
    CREATED(201, "Created"),
    ACCEPTED(202, "Accepted"),
    NO_CONTENT(204, "No Content"),

    // 3xx Redirection
    MOVED_PERMANENTLY(301, "Moved Permanently"),
    FOUND(302, "Found"),
    NOT_MODIFIED(304, "Not Modified"),

    // 4xx Client Error
    BAD_REQUEST(400, "Bad Request"),
    UNAUTHORIZED(401, "Unauthorized"),
    FORBIDDEN(403, "Forbidden"),
    NOT_FOUND(404, "Not Found"),
    METHOD_NOT_ALLOWED(405, "Method Not Allowed"),
    REQUEST_TIMEOUT(408, "Request Timeout"),
    CONFLICT(409, "Conflict"),
    PAYLOAD_TOO_LARGE(413, "Payload Too Large"),
    URI_TOO_LONG(414, "URI Too Long"),
    UNSUPPORTED_MEDIA_TYPE(415, "Unsupported Media Type"),
    TOO_MANY_REQUESTS(429, "Too Many Requests"),

    // 5xx Server Error
    INTERNAL_SERVER_ERROR(500, "Internal Server Error"),
    NOT_IMPLEMENTED(501, "Not Implemented"),
    BAD_GATEWAY(502, "Bad Gateway"),
    SERVICE_UNAVAILABLE(503, "Service Unavailable"),
    GATEWAY_TIMEOUT(504, "Gateway Timeout");

    private final int code;
    private final String reasonPhrase;

    HttpStatus(int code, String reasonPhrase) {
        this.code = code;
        this.reasonPhrase = reasonPhrase;
    }

    public int getCode() {
        return code;
    }

    public String getReasonPhrase() {
        return reasonPhrase;
    }

    /**
     * Возвращает полную строку статуса для HTTP-ответа.
     * Например: "200 OK"
     */
    public String getStatusLine() {
        return code + " " + reasonPhrase;
    }

    /**
     * Находит HttpStatus по коду.
     *
     * @param code HTTP код
     * @return HttpStatus или null, если код не найден
     */
    public static HttpStatus fromCode(int code) {
        for (HttpStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        return null;
    }

    /**
     * Проверяет, является ли статус успешным (2xx).
     */
    public boolean isSuccess() {
        return code >= 200 && code < 300;
    }

    /**
     * Проверяет, является ли статус ошибкой клиента (4xx).
     */
    public boolean isClientError() {
        return code >= 400 && code < 500;
    }

    /**
     * Проверяет, является ли статус ошибкой сервера (5xx).
     */
    public boolean isServerError() {
        return code >= 500 && code < 600;
    }
}
