package ru.sotnichenko.lab4.handler;

import ru.sotnichenko.lab4.json.JsonBuilder;
import ru.sotnichenko.lab4.routing.RequestHandler;
import ru.sotnichenko.lab4.server.HttpRequest;
import ru.sotnichenko.lab4.server.HttpResponse;

import java.lang.management.*;
import java.util.concurrent.CompletableFuture;

/** Обработчик /health - состояние JVM. */
public class HealthHandler implements RequestHandler {

    private final long startTime = System.currentTimeMillis();

    @Override
    public CompletableFuture<HttpResponse> handle(HttpRequest request) {
        return CompletableFuture.supplyAsync(this::buildHealthResponse);
    }

    private HttpResponse buildHealthResponse() {
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        RuntimeMXBean runtimeBean = ManagementFactory.getRuntimeMXBean();
        OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();

        MemoryUsage heapUsage = memoryBean.getHeapMemoryUsage();
        MemoryUsage nonHeapUsage = memoryBean.getNonHeapMemoryUsage();

        long uptimeMs = System.currentTimeMillis() - startTime;
        long uptimeSeconds = uptimeMs / 1000;
        String uptimeFormatted = String.format("%02d:%02d:%02d",
                uptimeSeconds / 3600, (uptimeSeconds / 60) % 60, uptimeSeconds % 60);

        long totalGcCount = 0, totalGcTime = 0;
        for (GarbageCollectorMXBean gcBean : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (gcBean.getCollectionCount() >= 0) totalGcCount += gcBean.getCollectionCount();
            if (gcBean.getCollectionTime() >= 0) totalGcTime += gcBean.getCollectionTime();
        }

        String json = JsonBuilder.object()
                .put("status", "UP")
                .put("timestamp", System.currentTimeMillis())
                .put("uptime", JsonBuilder.object().put("ms", uptimeMs).put("formatted", uptimeFormatted))
                .put("jvm", JsonBuilder.object()
                        .put("version", System.getProperty("java.version"))
                        .put("vendor", System.getProperty("java.vendor"))
                        .put("vmName", runtimeBean.getVmName()))
                .put("memory", JsonBuilder.object()
                        .put("heap", JsonBuilder.object()
                                .put("usedMb", heapUsage.getUsed() / (1024 * 1024))
                                .put("committedMb", heapUsage.getCommitted() / (1024 * 1024))
                                .put("maxMb", heapUsage.getMax() / (1024 * 1024))
                                .put("usagePercent", Math.round((double) heapUsage.getUsed() / heapUsage.getMax() * 10000) / 100.0))
                        .put("nonHeap", JsonBuilder.object()
                                .put("usedMb", nonHeapUsage.getUsed() / (1024 * 1024))
                                .put("committedMb", nonHeapUsage.getCommitted() / (1024 * 1024))))
                .put("threads", JsonBuilder.object()
                        .put("current", threadBean.getThreadCount())
                        .put("peak", threadBean.getPeakThreadCount())
                        .put("daemon", threadBean.getDaemonThreadCount())
                        .put("totalStarted", threadBean.getTotalStartedThreadCount()))
                .put("gc", JsonBuilder.object().put("collections", totalGcCount).put("totalTimeMs", totalGcTime))
                .put("system", JsonBuilder.object()
                        .put("availableProcessors", osBean.getAvailableProcessors())
                        .put("arch", osBean.getArch())
                        .put("name", osBean.getName())
                        .put("loadAverage", osBean.getSystemLoadAverage()))
                .build();

        return HttpResponse.ok(json);
    }

    public static RequestHandler.SyncHandler sync() {
        HealthHandler handler = new HealthHandler();
        return request -> handler.buildHealthResponse();
    }
}
