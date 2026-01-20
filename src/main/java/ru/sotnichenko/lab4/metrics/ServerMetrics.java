package ru.sotnichenko.lab4.metrics;

import ru.sotnichenko.lab4.json.JsonBuilder;

import java.lang.management.ManagementFactory;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/** Метрики сервера: запросы, latency, соединения. */
public class ServerMetrics {

    private final long startTime;
    private final LongAdder totalRequests;
    private final LongAdder successfulRequests;
    private final LongAdder failedRequests;
    private final LongAdder totalResponseTimeNanos;
    private final AtomicLong activeConnections;
    private final AtomicLong totalConnections;
    private final AtomicLong bytesReceived;
    private final AtomicLong bytesSent;
    private final AtomicLong lastRequestCount;
    private final AtomicLong lastRpsTime;
    private volatile double currentRps;
    private final LatencyTracker latencyTracker;

    public ServerMetrics() {
        this.startTime = System.currentTimeMillis();
        this.totalRequests = new LongAdder();
        this.successfulRequests = new LongAdder();
        this.failedRequests = new LongAdder();
        this.totalResponseTimeNanos = new LongAdder();
        this.activeConnections = new AtomicLong(0);
        this.totalConnections = new AtomicLong(0);
        this.bytesReceived = new AtomicLong(0);
        this.bytesSent = new AtomicLong(0);
        this.lastRequestCount = new AtomicLong(0);
        this.lastRpsTime = new AtomicLong(System.currentTimeMillis());
        this.currentRps = 0.0;
        this.latencyTracker = new LatencyTracker();
    }

    public long recordRequestStart() {
        totalRequests.increment();
        return System.nanoTime();
    }

    public void recordRequestEnd(long startTimeNanos, boolean success) {
        long responseTime = System.nanoTime() - startTimeNanos;
        totalResponseTimeNanos.add(responseTime);
        latencyTracker.record(responseTime);
        if (success) successfulRequests.increment();
        else failedRequests.increment();
        updateRps();
    }

    private void updateRps() {
        long now = System.currentTimeMillis();
        long lastTime = lastRpsTime.get();
        long elapsed = now - lastTime;
        if (elapsed >= 1000 && lastRpsTime.compareAndSet(lastTime, now)) {
            long currentCount = totalRequests.sum();
            long lastCount = lastRequestCount.getAndSet(currentCount);
            currentRps = (currentCount - lastCount) * 1000.0 / elapsed;
        }
    }

    public void recordConnectionOpened() { activeConnections.incrementAndGet(); totalConnections.incrementAndGet(); }
    public void recordConnectionClosed() { activeConnections.decrementAndGet(); }
    public void recordBytesReceived(long bytes) { bytesReceived.addAndGet(bytes); }
    public void recordBytesSent(long bytes) { bytesSent.addAndGet(bytes); }

    public long getUptimeMs() { return System.currentTimeMillis() - startTime; }
    public long getUptimeSeconds() { return getUptimeMs() / 1000; }
    public long getTotalRequests() { return totalRequests.sum(); }
    public long getSuccessfulRequests() { return successfulRequests.sum(); }
    public long getFailedRequests() { return failedRequests.sum(); }
    public double getSuccessRate() { long t = getTotalRequests(); return t == 0 ? 100.0 : (double) getSuccessfulRequests() / t * 100.0; }
    public double getCurrentRps() { updateRps(); return currentRps; }
    public double getAverageResponseTimeMs() { long t = getTotalRequests(); return t == 0 ? 0.0 : totalResponseTimeNanos.sum() / 1_000_000.0 / t; }
    public long getActiveConnections() { return activeConnections.get(); }
    public long getTotalConnections() { return totalConnections.get(); }
    public long getBytesReceived() { return bytesReceived.get(); }
    public long getBytesSent() { return bytesSent.get(); }
    public double getLatencyP50() { return latencyTracker.getPercentile(50) / 1_000_000.0; }
    public double getLatencyP95() { return latencyTracker.getPercentile(95) / 1_000_000.0; }
    public double getLatencyP99() { return latencyTracker.getPercentile(99) / 1_000_000.0; }

    public long getJvmHeapUsed() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }
    public long getJvmHeapMax() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getMax(); }
    public double getJvmHeapUsagePercent() { long max = getJvmHeapMax(); return max <= 0 ? 0.0 : (double) getJvmHeapUsed() / max * 100.0; }
    public int getJvmThreadCount() { return ManagementFactory.getThreadMXBean().getThreadCount(); }
    public int getJvmPeakThreadCount() { return ManagementFactory.getThreadMXBean().getPeakThreadCount(); }
    public int getAvailableProcessors() { return Runtime.getRuntime().availableProcessors(); }

    public void reset() {
        totalRequests.reset(); successfulRequests.reset(); failedRequests.reset(); totalResponseTimeNanos.reset();
        bytesReceived.set(0); bytesSent.set(0); lastRequestCount.set(0); currentRps = 0.0; latencyTracker.reset();
    }

    public String toJson() {
        return JsonBuilder.object()
                .put("uptime", JsonBuilder.object().put("ms", getUptimeMs()).put("seconds", getUptimeSeconds()))
                .put("requests", JsonBuilder.object()
                        .put("total", getTotalRequests()).put("successful", getSuccessfulRequests())
                        .put("failed", getFailedRequests()).put("successRate", Math.round(getSuccessRate() * 100) / 100.0))
                .put("throughput", JsonBuilder.object().put("rps", Math.round(getCurrentRps() * 100) / 100.0))
                .put("latency", JsonBuilder.object()
                        .put("avgMs", Math.round(getAverageResponseTimeMs() * 100) / 100.0)
                        .put("p50Ms", Math.round(getLatencyP50() * 100) / 100.0)
                        .put("p95Ms", Math.round(getLatencyP95() * 100) / 100.0)
                        .put("p99Ms", Math.round(getLatencyP99() * 100) / 100.0))
                .put("connections", JsonBuilder.object().put("active", getActiveConnections()).put("total", getTotalConnections()))
                .put("bandwidth", JsonBuilder.object().put("receivedBytes", getBytesReceived()).put("sentBytes", getBytesSent()))
                .put("jvm", JsonBuilder.object()
                        .put("heapUsedMb", getJvmHeapUsed() / (1024 * 1024)).put("heapMaxMb", getJvmHeapMax() / (1024 * 1024))
                        .put("heapUsagePercent", Math.round(getJvmHeapUsagePercent() * 100) / 100.0)
                        .put("threads", getJvmThreadCount()).put("peakThreads", getJvmPeakThreadCount())
                        .put("availableProcessors", getAvailableProcessors()))
                .build();
    }

    /** Трекер latency с reservoir sampling. */
    private static class LatencyTracker {
        private static final int RESERVOIR_SIZE = 10000;
        private final long[] reservoir = new long[RESERVOIR_SIZE];
        private final AtomicLong count = new AtomicLong(0);
        private int index = 0;

        synchronized void record(long valueNanos) {
            long n = count.incrementAndGet();
            if (n <= RESERVOIR_SIZE) reservoir[(int) (n - 1)] = valueNanos;
            else { int slot = (int) (Math.random() * n); if (slot < RESERVOIR_SIZE) reservoir[slot] = valueNanos; }
            index = (int) Math.min(n, RESERVOIR_SIZE);
        }

        synchronized double getPercentile(int percentile) {
            if (index == 0) return 0.0;
            long[] sorted = new long[index];
            System.arraycopy(reservoir, 0, sorted, 0, index);
            java.util.Arrays.sort(sorted);
            int idx = Math.max(0, Math.min((int) Math.ceil(percentile / 100.0 * sorted.length) - 1, sorted.length - 1));
            return sorted[idx];
        }

        synchronized void reset() { count.set(0); index = 0; }
    }
}
