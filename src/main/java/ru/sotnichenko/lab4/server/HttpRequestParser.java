package ru.sotnichenko.lab4.server;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Парсер HTTP-запросов из байтов в HttpRequest. */
public class HttpRequestParser {

    private static final String CRLF = "\r\n";
    private static final String HEADER_SEPARATOR = ": ";
    private static final int MAX_HEADER_SIZE = 8192;
    private static final int MAX_BODY_SIZE = 10 * 1024 * 1024;

    /** Результат парсинга. */
    public static class ParseResult {
        private final HttpRequest request;
        private final boolean needMoreData;
        private final int bytesConsumed;
        private final String error;

        private ParseResult(HttpRequest request, boolean needMoreData, int bytesConsumed, String error) {
            this.request = request;
            this.needMoreData = needMoreData;
            this.bytesConsumed = bytesConsumed;
            this.error = error;
        }

        public static ParseResult success(HttpRequest request, int bytesConsumed) {
            return new ParseResult(request, false, bytesConsumed, null);
        }

        public static ParseResult needMoreData() {
            return new ParseResult(null, true, 0, null);
        }

        public static ParseResult error(String error) {
            return new ParseResult(null, false, 0, error);
        }

        public HttpRequest getRequest() { return request; }
        public boolean isComplete() { return request != null; }
        public boolean isNeedMoreData() { return needMoreData; }
        public int getBytesConsumed() { return bytesConsumed; }
        public boolean hasError() { return error != null; }
        public String getError() { return error; }
    }

    /** Парсит HTTP-запрос из ByteBuffer. */
    public ParseResult parse(ByteBuffer buffer) {
        buffer.mark();
        byte[] data = new byte[buffer.remaining()];
        buffer.get(data);
        buffer.reset();

        String rawRequest = new String(data, StandardCharsets.UTF_8);

        int headerEndIndex = rawRequest.indexOf(CRLF + CRLF);
        if (headerEndIndex == -1) {
            if (data.length > MAX_HEADER_SIZE) return ParseResult.error("Headers too large");
            return ParseResult.needMoreData();
        }

        String headerSection = rawRequest.substring(0, headerEndIndex);
        String[] lines = headerSection.split(CRLF);
        if (lines.length == 0) return ParseResult.error("Empty request");

        String[] requestParts = lines[0].split(" ");
        if (requestParts.length != 3) return ParseResult.error("Invalid request line: " + lines[0]);

        HttpMethod method = HttpMethod.fromString(requestParts[0]);
        if (method == null) return ParseResult.error("Unknown HTTP method: " + requestParts[0]);

        String rawPath = requestParts[1];
        String httpVersion = requestParts[2];

        String path;
        Map<String, String> queryParams = new HashMap<>();
        int queryIndex = rawPath.indexOf('?');
        if (queryIndex != -1) {
            path = rawPath.substring(0, queryIndex);
            queryParams = parseQueryString(rawPath.substring(queryIndex + 1));
        } else {
            path = rawPath;
        }

        try {
            path = URLDecoder.decode(path, "UTF-8");
        } catch (UnsupportedEncodingException e) { }

        Map<String, String> headers = new HashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int separatorIndex = lines[i].indexOf(HEADER_SEPARATOR);
            if (separatorIndex != -1) {
                String name = lines[i].substring(0, separatorIndex).trim();
                String value = lines[i].substring(separatorIndex + HEADER_SEPARATOR.length()).trim();
                headers.put(name.toLowerCase(), value);
            }
        }

        int contentLength = 0;
        String contentLengthHeader = headers.get("content-length");
        if (contentLengthHeader != null) {
            try {
                contentLength = Integer.parseInt(contentLengthHeader);
                if (contentLength > MAX_BODY_SIZE) return ParseResult.error("Body too large");
            } catch (NumberFormatException e) {
                return ParseResult.error("Invalid Content-Length");
            }
        }

        String transferEncoding = headers.get("transfer-encoding");
        if ("chunked".equalsIgnoreCase(transferEncoding)) {
            return ParseResult.error("Chunked encoding not supported");
        }

        int bodyStartIndex = headerEndIndex + 4;
        int totalExpectedLength = bodyStartIndex + contentLength;

        if (data.length < totalExpectedLength) return ParseResult.needMoreData();

        byte[] body = null;
        if (contentLength > 0) {
            body = new byte[contentLength];
            System.arraycopy(data, bodyStartIndex, body, 0, contentLength);
        }

        HttpRequest request = HttpRequest.builder()
                .method(method)
                .path(path)
                .rawPath(rawPath)
                .httpVersion(httpVersion)
                .headers(headers)
                .queryParams(queryParams)
                .body(body)
                .build();

        return ParseResult.success(request, totalExpectedLength);
    }

    private Map<String, String> parseQueryString(String queryString) {
        Map<String, String> params = new HashMap<>();
        if (queryString == null || queryString.isEmpty()) return params;

        for (String pair : queryString.split("&")) {
            int eqIndex = pair.indexOf('=');
            try {
                if (eqIndex > 0) {
                    String name = URLDecoder.decode(pair.substring(0, eqIndex), "UTF-8");
                    String value = eqIndex < pair.length() - 1
                            ? URLDecoder.decode(pair.substring(eqIndex + 1), "UTF-8") : "";
                    params.put(name, value);
                } else if (!pair.isEmpty()) {
                    params.put(URLDecoder.decode(pair, "UTF-8"), "");
                }
            } catch (UnsupportedEncodingException e) { }
        }
        return params;
    }

    /** Парсит HTTP-запрос из строки. */
    public ParseResult parse(String rawRequest) {
        return parse(ByteBuffer.wrap(rawRequest.getBytes(StandardCharsets.UTF_8)));
    }
}
