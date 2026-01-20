package ru.sotnichenko.lab4.benchmark;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import ru.sotnichenko.lab4.json.JsonBuilder;
import ru.sotnichenko.lab4.json.JsonParser;
import ru.sotnichenko.lab4.routing.RequestHandler;
import ru.sotnichenko.lab4.routing.Route;
import ru.sotnichenko.lab4.routing.Router;
import ru.sotnichenko.lab4.server.*;

import java.nio.ByteBuffer;
import java.util.concurrent.TimeUnit;

/** JMH бенчмарки компонентов сервера. */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class ServerBenchmark {

    private JsonParser jsonParser;
    private String simpleJson;
    private String complexJson;
    private HttpRequestParser httpParser;
    private String simpleGetRequest;
    private String postRequestWithBody;
    private ByteBuffer getRequestBuffer;
    private Router router;
    private HttpRequest getRequest;
    private HttpRequest postRequest;
    private HttpRequest pathParamRequest;
    private Route simpleRoute;
    private Route paramRoute;

    @Setup(Level.Trial)
    public void setup() {
        jsonParser = new JsonParser();
        simpleJson = "{\"name\":\"John\",\"age\":30,\"active\":true}";
        complexJson = JsonBuilder.object()
                .put("user", JsonBuilder.object()
                        .put("id", 12345).put("name", "John Doe").put("email", "john@example.com")
                        .put("roles", JsonBuilder.array().add("admin").add("user").add("moderator")))
                .put("metadata", JsonBuilder.object().put("created", System.currentTimeMillis()).put("version", "1.0.0"))
                .put("items", JsonBuilder.array()
                        .add(JsonBuilder.object().put("id", 1).put("value", "item1"))
                        .add(JsonBuilder.object().put("id", 2).put("value", "item2"))
                        .add(JsonBuilder.object().put("id", 3).put("value", "item3")))
                .build();

        httpParser = new HttpRequestParser();
        simpleGetRequest = "GET /api/users?page=1&limit=10 HTTP/1.1\r\n" +
                "Host: localhost:8080\r\nUser-Agent: Benchmark/1.0\r\nAccept: application/json\r\n\r\n";

        String body = "{\"name\":\"test\",\"value\":123}";
        postRequestWithBody = "POST /api/data HTTP/1.1\r\n" +
                "Host: localhost:8080\r\nContent-Type: application/json\r\nContent-Length: " + body.length() + "\r\n\r\n" + body;

        getRequestBuffer = ByteBuffer.wrap(simpleGetRequest.getBytes());

        router = new Router();
        for (int i = 0; i < 10; i++) {
            final int idx = i;
            router.get("/api/resource" + i, (RequestHandler.SyncHandler) req -> HttpResponse.ok("{\"id\":" + idx + "}"));
        }
        router.get("/api/users/{id}", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{\"userId\":\"" + req.getPathParam("id") + "\"}"));
        router.post("/api/data", (RequestHandler.SyncHandler) req -> HttpResponse.ok("{\"received\":true}"));

        getRequest = HttpRequest.builder().method(HttpMethod.GET).path("/api/resource5").build();
        postRequest = HttpRequest.builder().method(HttpMethod.POST).path("/api/data").body("{\"test\":true}").build();
        pathParamRequest = HttpRequest.builder().method(HttpMethod.GET).path("/api/users/12345").build();

        simpleRoute = new Route(HttpMethod.GET, "/api/simple/path", RequestHandler.sync(req -> HttpResponse.ok("{}")));
        paramRoute = new Route(HttpMethod.GET, "/api/users/{userId}/posts/{postId}", RequestHandler.sync(req -> HttpResponse.ok("{}")));
    }

    @Benchmark public Object parseSimpleJson() throws Exception { return jsonParser.parse(simpleJson); }
    @Benchmark public Object parseComplexJson() throws Exception { return jsonParser.parse(complexJson); }
    @Benchmark public String buildSimpleJson() { return JsonBuilder.object().put("name", "John").put("age", 30).put("active", true).build(); }
    @Benchmark public String buildComplexJson() {
        return JsonBuilder.object()
                .put("user", JsonBuilder.object().put("id", 12345).put("name", "John Doe").put("email", "john@example.com"))
                .put("items", JsonBuilder.array().add("item1").add("item2").add("item3")).build();
    }

    @Benchmark public HttpRequestParser.ParseResult parseSimpleGetRequest() { return httpParser.parse(simpleGetRequest); }
    @Benchmark public HttpRequestParser.ParseResult parsePostRequestWithBody() { return httpParser.parse(postRequestWithBody); }
    @Benchmark public HttpRequestParser.ParseResult parseGetRequestBuffer() { getRequestBuffer.rewind(); return httpParser.parse(getRequestBuffer); }

    @Benchmark public HttpResponse routeGetRequest() { return router.route(getRequest).join(); }
    @Benchmark public HttpResponse routePostRequest() { return router.route(postRequest).join(); }
    @Benchmark public HttpResponse routeWithPathParams() { return router.route(pathParamRequest).join(); }

    @Benchmark public boolean matchSimpleRoute() { return simpleRoute.matchesPath("/api/simple/path"); }
    @Benchmark public boolean matchParamRoute() { return paramRoute.matchesPath("/api/users/123/posts/456"); }
    @Benchmark public java.util.Map<String, String> extractPathParams() { return paramRoute.extractPathParams("/api/users/123/posts/456"); }

    @Benchmark public byte[] buildHttpResponse() { return HttpResponse.ok("{\"status\":\"ok\",\"data\":{\"id\":1,\"name\":\"test\"}}").setHeader("X-Custom-Header", "value").toBytes(); }
    @Benchmark public HttpResponse createErrorResponse() { return HttpResponse.badRequest("Invalid input parameter"); }

    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder().include(ServerBenchmark.class.getSimpleName()).forks(1).warmupIterations(3).measurementIterations(5).build();
        new Runner(opt).run();
    }
}
