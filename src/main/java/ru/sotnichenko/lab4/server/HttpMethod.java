package ru.sotnichenko.lab4.server;

/**
 * HTTP методы, поддерживаемые сервером.
 */
public enum HttpMethod {
    GET,
    POST,
    PUT,
    DELETE,
    PATCH,
    HEAD,
    OPTIONS;

    /**
     * Парсит строку в HttpMethod.
     *
     * @param method строковое представление метода
     * @return HttpMethod или null, если метод не поддерживается
     */
    public static HttpMethod fromString(String method) {
        if (method == null || method.isEmpty()) {
            return null;
        }
        try {
            return valueOf(method.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
