package ru.sotnichenko.lab4.routing;

import ru.sotnichenko.lab4.server.HttpMethod;
import ru.sotnichenko.lab4.server.HttpRequest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Маршрут с поддержкой path-параметров вида /users/{id}. */
public class Route {

    private final HttpMethod method;
    private final String pathPattern;
    private final RequestHandler handler;
    private final Pattern compiledPattern;
    private final List<String> paramNames;

    public Route(HttpMethod method, String pathPattern, RequestHandler handler) {
        this.method = method;
        this.pathPattern = pathPattern;
        this.handler = handler;
        this.paramNames = new ArrayList<>();
        this.compiledPattern = compilePattern(pathPattern);
    }

    /** Компилирует паттерн пути в regex. */
    private Pattern compilePattern(String pathPattern) {
        StringBuilder regex = new StringBuilder("^");
        int i = 0;

        while (i < pathPattern.length()) {
            char c = pathPattern.charAt(i);

            if (c == '{') {
                int end = pathPattern.indexOf('}', i);
                if (end == -1) {
                    throw new IllegalArgumentException("Unclosed path parameter in: " + pathPattern);
                }
                String paramName = pathPattern.substring(i + 1, end);
                paramNames.add(paramName);
                regex.append("([^/]+)");
                i = end + 1;
            } else if (c == '*') {
                regex.append(".*");
                i++;
            } else if ("[](){}\\^$.|?+".indexOf(c) != -1) {
                regex.append("\\").append(c);
                i++;
            } else {
                regex.append(c);
                i++;
            }
        }

        regex.append("$");
        return Pattern.compile(regex.toString());
    }

    /** Проверяет соответствие запроса маршруту. */
    public boolean matches(HttpRequest request) {
        if (method != request.getMethod()) {
            return false;
        }
        return compiledPattern.matcher(request.getPath()).matches();
    }

    /** Проверяет соответствие пути (без проверки метода). */
    public boolean matchesPath(String path) {
        return compiledPattern.matcher(path).matches();
    }

    /** Извлекает path-параметры из пути. */
    public Map<String, String> extractPathParams(String path) {
        Map<String, String> params = new HashMap<>();
        Matcher matcher = compiledPattern.matcher(path);

        if (matcher.matches()) {
            for (int i = 0; i < paramNames.size(); i++) {
                params.put(paramNames.get(i), matcher.group(i + 1));
            }
        }

        return params;
    }

    /** Устанавливает path-параметры в запрос. */
    public void applyPathParams(HttpRequest request) {
        Map<String, String> params = extractPathParams(request.getPath());
        for (Map.Entry<String, String> entry : params.entrySet()) {
            request.setPathParam(entry.getKey(), entry.getValue());
        }
    }

    public HttpMethod getMethod() {
        return method;
    }

    public String getPathPattern() {
        return pathPattern;
    }

    public RequestHandler getHandler() {
        return handler;
    }

    public List<String> getParamNames() {
        return new ArrayList<>(paramNames);
    }

    @Override
    public String toString() {
        return method + " " + pathPattern;
    }
}
