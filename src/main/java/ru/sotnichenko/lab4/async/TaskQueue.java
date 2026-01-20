package ru.sotnichenko.lab4.async;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** Очередь задач с метриками. */
public class TaskQueue<T> {

    private final BlockingQueue<TaskWrapper<T>> queue;
    private final int maxCapacity;
    private final AtomicLong totalEnqueued;
    private final AtomicLong totalDequeued;
    private final AtomicLong totalRejected;
    private final AtomicLong totalWaitTimeNanos;

    public TaskQueue() { this(Integer.MAX_VALUE); }

    public TaskQueue(int maxCapacity) {
        this.maxCapacity = maxCapacity;
        this.queue = new LinkedBlockingQueue<>(maxCapacity);
        this.totalEnqueued = new AtomicLong(0);
        this.totalDequeued = new AtomicLong(0);
        this.totalRejected = new AtomicLong(0);
        this.totalWaitTimeNanos = new AtomicLong(0);
    }

    public boolean offer(T task) {
        boolean added = queue.offer(new TaskWrapper<>(task));
        if (added) totalEnqueued.incrementAndGet();
        else totalRejected.incrementAndGet();
        return added;
    }

    public boolean offer(T task, long timeout, TimeUnit unit) throws InterruptedException {
        boolean added = queue.offer(new TaskWrapper<>(task), timeout, unit);
        if (added) totalEnqueued.incrementAndGet();
        else totalRejected.incrementAndGet();
        return added;
    }

    public void put(T task) throws InterruptedException {
        queue.put(new TaskWrapper<>(task));
        totalEnqueued.incrementAndGet();
    }

    public T take() throws InterruptedException {
        TaskWrapper<T> wrapper = queue.take();
        totalWaitTimeNanos.addAndGet(System.nanoTime() - wrapper.enqueuedAt);
        totalDequeued.incrementAndGet();
        return wrapper.task;
    }

    public T poll(long timeout, TimeUnit unit) throws InterruptedException {
        TaskWrapper<T> wrapper = queue.poll(timeout, unit);
        if (wrapper != null) {
            totalWaitTimeNanos.addAndGet(System.nanoTime() - wrapper.enqueuedAt);
            totalDequeued.incrementAndGet();
            return wrapper.task;
        }
        return null;
    }

    public T poll() {
        TaskWrapper<T> wrapper = queue.poll();
        if (wrapper != null) {
            totalWaitTimeNanos.addAndGet(System.nanoTime() - wrapper.enqueuedAt);
            totalDequeued.incrementAndGet();
            return wrapper.task;
        }
        return null;
    }

    public int size() { return queue.size(); }
    public boolean isEmpty() { return queue.isEmpty(); }
    public boolean isFull() { return queue.size() >= maxCapacity; }
    public int getMaxCapacity() { return maxCapacity; }
    public long getTotalEnqueued() { return totalEnqueued.get(); }
    public long getTotalDequeued() { return totalDequeued.get(); }
    public long getTotalRejected() { return totalRejected.get(); }

    public double getAverageWaitTimeNanos() {
        long dequeued = totalDequeued.get();
        return dequeued == 0 ? 0.0 : (double) totalWaitTimeNanos.get() / dequeued;
    }

    public double getAverageWaitTimeMs() { return getAverageWaitTimeNanos() / 1_000_000.0; }
    public void clear() { queue.clear(); }

    private static class TaskWrapper<T> {
        final T task;
        final long enqueuedAt;
        TaskWrapper(T task) { this.task = task; this.enqueuedAt = System.nanoTime(); }
    }
}
