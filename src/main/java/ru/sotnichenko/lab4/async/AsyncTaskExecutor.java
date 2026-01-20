package ru.sotnichenko.lab4.async;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Асинхронный исполнитель задач с пулом потоков. */
public class AsyncTaskExecutor {

    private final String name;
    private final int corePoolSize;
    private final int maxPoolSize;
    private final long keepAliveTimeMs;
    private final TaskQueue<Runnable> taskQueue;
    private final List<Worker> workers;
    private final AtomicBoolean running;
    private final AtomicInteger activeWorkers;
    private final AtomicLong completedTasks;
    private final AtomicLong failedTasks;
    private final AtomicLong totalExecutionTimeNanos;

    public AsyncTaskExecutor(int poolSize) {
        this("AsyncTaskExecutor", poolSize, poolSize, 60000, 10000);
    }

    public AsyncTaskExecutor(String name, int corePoolSize, int maxPoolSize,
                              long keepAliveTimeMs, int queueCapacity) {
        this.name = name;
        this.corePoolSize = corePoolSize;
        this.maxPoolSize = maxPoolSize;
        this.keepAliveTimeMs = keepAliveTimeMs;
        this.taskQueue = new TaskQueue<>(queueCapacity);
        this.workers = new ArrayList<>();
        this.running = new AtomicBoolean(true);
        this.activeWorkers = new AtomicInteger(0);
        this.completedTasks = new AtomicLong(0);
        this.failedTasks = new AtomicLong(0);
        this.totalExecutionTimeNanos = new AtomicLong(0);

        for (int i = 0; i < corePoolSize; i++) {
            startWorker(true);
        }
    }

    public <T> CompletableFuture<T> submit(Task<T> task) {
        if (!running.get()) {
            CompletableFuture<T> future = new CompletableFuture<>();
            future.completeExceptionally(new RejectedExecutionException("Executor is shutdown"));
            return future;
        }

        CompletableFuture<T> future = new CompletableFuture<>();

        Runnable wrapper = () -> {
            long startTime = System.nanoTime();
            try {
                T result = task.call();
                future.complete(result);
                completedTasks.incrementAndGet();
            } catch (Exception e) {
                future.completeExceptionally(e);
                failedTasks.incrementAndGet();
            } finally {
                totalExecutionTimeNanos.addAndGet(System.nanoTime() - startTime);
            }
        };

        if (!taskQueue.offer(wrapper)) {
            synchronized (workers) {
                if (workers.size() < maxPoolSize) startWorker(false);
            }
            if (!taskQueue.offer(wrapper)) {
                future.completeExceptionally(new RejectedExecutionException("Task queue is full"));
            }
        }

        return future;
    }

    public CompletableFuture<Void> submit(Runnable runnable) {
        return submit(Task.fromRunnable(runnable));
    }

    public <T> CompletableFuture<T> submit(Callable<T> callable) {
        return submit(Task.fromCallable(callable));
    }

    public <T> void execute(Task<T> task, TaskCallback<T> callback) {
        submit(task).whenComplete((result, error) -> {
            if (error != null) callback.onError(error);
            else callback.onSuccess(result);
        });
    }

    private void startWorker(boolean core) {
        Worker worker = new Worker(core);
        synchronized (workers) {
            workers.add(worker);
        }
        Thread thread = new Thread(worker, name + "-worker-" + workers.size());
        thread.setDaemon(true);
        thread.start();
    }

    public void shutdown() { running.set(false); }

    public void shutdownNow() {
        running.set(false);
        synchronized (workers) {
            for (Worker worker : workers) worker.interrupt();
        }
        taskQueue.clear();
    }

    public boolean awaitTermination(long timeout, TimeUnit unit) throws InterruptedException {
        long deadline = System.currentTimeMillis() + unit.toMillis(timeout);
        while (System.currentTimeMillis() < deadline) {
            if (taskQueue.isEmpty() && activeWorkers.get() == 0) return true;
            Thread.sleep(10);
        }
        return taskQueue.isEmpty() && activeWorkers.get() == 0;
    }

    public boolean isRunning() { return running.get(); }
    public boolean isTerminated() { return !running.get() && taskQueue.isEmpty() && activeWorkers.get() == 0; }
    public int getActiveWorkerCount() { return activeWorkers.get(); }
    public int getWorkerCount() { synchronized (workers) { return workers.size(); } }
    public int getQueueSize() { return taskQueue.size(); }
    public long getCompletedTaskCount() { return completedTasks.get(); }
    public long getFailedTaskCount() { return failedTasks.get(); }

    public double getAverageExecutionTimeMs() {
        long completed = completedTasks.get() + failedTasks.get();
        return completed == 0 ? 0.0 : totalExecutionTimeNanos.get() / 1_000_000.0 / completed;
    }

    public double getAverageQueueWaitTimeMs() { return taskQueue.getAverageWaitTimeMs(); }
    public long getRejectedTaskCount() { return taskQueue.getTotalRejected(); }
    public String getName() { return name; }
    public int getCorePoolSize() { return corePoolSize; }
    public int getMaxPoolSize() { return maxPoolSize; }

    /** Воркер - поток выполнения задач. */
    private class Worker implements Runnable {
        private final boolean core;
        private volatile Thread thread;

        Worker(boolean core) { this.core = core; }

        @Override
        public void run() {
            this.thread = Thread.currentThread();

            while (running.get() || !taskQueue.isEmpty()) {
                try {
                    Runnable task;
                    if (core) {
                        task = taskQueue.take();
                    } else {
                        task = taskQueue.poll(keepAliveTimeMs, TimeUnit.MILLISECONDS);
                        if (task == null) break;
                    }

                    activeWorkers.incrementAndGet();
                    try {
                        task.run();
                    } finally {
                        activeWorkers.decrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    System.err.println("Worker error: " + e.getMessage());
                }
            }

            synchronized (workers) { workers.remove(this); }
        }

        void interrupt() { if (thread != null) thread.interrupt(); }
    }

    /** Callback для обработки результата. */
    @FunctionalInterface
    public interface TaskCallback<T> {
        void onSuccess(T result);
        default void onError(Throwable error) {
            System.err.println("Task error: " + error.getMessage());
        }
    }
}
