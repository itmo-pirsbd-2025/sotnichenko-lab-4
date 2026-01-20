package ru.sotnichenko.lab4.server;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** HTTP-запрос с методом, путём, заголовками и телом. */
public class HttpRequest {

    private final HttpMethod method;
    private final String path;
    private final String rawPath;
    private final String httpVersion;
    private final Map<String, String> headers;
    private final Map<String, String> queryParams;
    private final Map<String, String> pathParams;
    private final byte[] body;
    private final long receivedAt;

    private HttpRequest(Builder builder) {
        this.method = builder.method;
        this.path = builder.path;
        this.rawPath = builder.rawPath;
        this.httpVersion = builder.httpVersion;
        this.headers = Collections.unmodifiableMap(new HashMap<>(builder.headers));
        this.queryParams = Collections.unmodifiableMap(new HashMap<>(builder.queryParams));
        this.pathParams = new HashMap<>(builder.pathParams);
        this.body = builder.body;
        this.receivedAt = System.currentTimeMillis();
    }

    public HttpMethod getMethod() { return method; }
    public String getPath() { return path; }
    public String getRawPath() { return rawPath; }
    public String getHttpVersion() { return httpVersion; }
    public Map<String, String> getHeaders() { return headers; }
    public String getHeader(String name) { return headers.get(name.toLowerCase()); }
    public Map<String, String> getQueryParams() { return queryParams; }
    public String getQueryParam(String name) { return queryParams.get(name); }
    public Map<String, String> getPathParams() { return pathParams; }
    public String getPathParam(String name) { return pathParams.get(name); }
    public void setPathParam(String name, String value) { pathParams.put(name, value); }
    public byte[] getBody() { return body; }
    public long getReceivedAt() { return receivedAt; }

    public String getBodyAsString() {
        return (body == null || body.length == 0) ? "" : new String(body);
    }

    public int getContentLength() {
        String contentLength = getHeader("content-length");
        if (contentLength != null) {
            try {
                return Integer.parseInt(contentLength);
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return body != null ? body.length : 0;
    }

    public String getContentType() { return getHeader("content-type"); }
    public boolean hasBody() { return body != null && body.length > 0; }
    public boolean isJson() {
        String ct = getContentType();
        return ct != null && ct.contains("application/json");
    }

    @Override
    public String toString() {
        return "HttpRequest{method=" + method + ", path='" + path + "', headers=" + headers.size() +
                ", bodyLength=" + (body != null ? body.length : 0) + '}';
    }

    public static Builder builder() { return new Builder(); }

    /** Builder для HttpRequest. */
    public static class Builder {
        private HttpMethod method;
        private String path;
        private String rawPath;
        private String httpVersion = "HTTP/1.1";
        private final Map<String, String> headers = new HashMap<>();
        private final Map<String, String> queryParams = new HashMap<>();
        private final Map<String, String> pathParams = new HashMap<>();
        private byte[] body;

        public Builder method(HttpMethod method) { this.method = method; return this; }
        public Builder path(String path) { this.path = path; return this; }
        public Builder rawPath(String rawPath) { this.rawPath = rawPath; return this; }
        public Builder httpVersion(String httpVersion) { this.httpVersion = httpVersion; return this; }
        public Builder header(String name, String value) { this.headers.put(name.toLowerCase(), value); return this; }
        public Builder headers(Map<String, String> headers) { headers.forEach((k, v) -> this.headers.put(k.toLowerCase(), v)); return this; }
        public Builder queryParam(String name, String value) { this.queryParams.put(name, value); return this; }
        public Builder queryParams(Map<String, String> params) { this.queryParams.putAll(params); return this; }
        public Builder pathParam(String name, String value) { this.pathParams.put(name, value); return this; }
        public Builder body(byte[] body) { this.body = body; return this; }
        public Builder body(String body) { this.body = body != null ? body.getBytes() : null; return this; }

        public HttpRequest build() {
            if (method == null) throw new IllegalStateException("HTTP method is required");
            if (path == null || path.isEmpty()) throw new IllegalStateException("Path is required");
            return new HttpRequest(this);
        }
    }
}
