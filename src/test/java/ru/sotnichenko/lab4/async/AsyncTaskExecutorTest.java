package ru.sotnichenko.lab4.async;

import org.junit.jupiter.api.*;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты для AsyncTaskExecutor.
 */
@DisplayName("AsyncTaskExecutor Tests")
class AsyncTaskExecutorTest {

    private AsyncTaskExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new AsyncTaskExecutor(2);
    }

    @AfterEach
    void tearDown() {
        if (executor != null && executor.isRunning()) {
            executor.shutdownNow();
        }
    }

    @Nested
    @DisplayName("Выполнение задач")
    class TaskExecutionTests {

        @Test
        @DisplayName("Простая задача")
        void executeSimpleTask() throws Exception {
            CompletableFuture<Integer> future = executor.submit(() -> 42);

            Integer result = future.get(1, TimeUnit.SECONDS);
            assertEquals(42, result);
        }

        @Test
        @DisplayName("Runnable задача")
        void executeRunnableTask() throws Exception {
            AtomicInteger counter = new AtomicInteger(0);

            CompletableFuture<Void> future = executor.submit((Runnable) counter::incrementAndGet);

            future.get(1, TimeUnit.SECONDS);
            assertEquals(1, counter.get());
        }

        @Test
        @DisplayName("Множественные задачи")
        void executeMultipleTasks() throws Exception {
            int taskCount = 100;
            AtomicInteger counter = new AtomicInteger(0);

            CompletableFuture<?>[] futures = new CompletableFuture[taskCount];
            for (int i = 0; i < taskCount; i++) {
                futures[i] = executor.submit(() -> counter.incrementAndGet());
            }

            CompletableFuture.allOf(futures).get(5, TimeUnit.SECONDS);
            assertEquals(taskCount, counter.get());
        }

        @Test
        @DisplayName("Задача с исключением")
        void executeTaskWithException() {
            CompletableFuture<Object> future = executor.submit(() -> {
                throw new RuntimeException("Test error");
            });

            assertThrows(ExecutionException.class, () -> future.get(1, TimeUnit.SECONDS));
        }
    }

    @Nested
    @DisplayName("Метрики")
    class MetricsTests {

        @Test
        @DisplayName("Счётчик завершённых задач")
        void completedTaskCount() throws Exception {
            int taskCount = 10;

            for (int i = 0; i < taskCount; i++) {
                executor.submit(() -> {
                    Thread.sleep(10);
                    return null;
                }).get();
            }

            assertEquals(taskCount, executor.getCompletedTaskCount());
        }

        @Test
        @DisplayName("Счётчик неудачных задач")
        void failedTaskCount() {
            int failCount = 5;

            for (int i = 0; i < failCount; i++) {
                CompletableFuture<Object> future = executor.submit(() -> {
                    throw new RuntimeException("Fail");
                });
                try {
                    future.get();
                } catch (Exception ignored) {
                }
            }

            assertEquals(failCount, executor.getFailedTaskCount());
        }

        @Test
        @DisplayName("Количество воркеров")
        void workerCount() {
            assertEquals(2, executor.getWorkerCount());
        }
    }

    @Nested
    @DisplayName("Жизненный цикл")
    class LifecycleTests {

        @Test
        @DisplayName("isRunning после создания")
        void isRunningAfterCreate() {
            assertTrue(executor.isRunning());
        }

        @Test
        @DisplayName("Shutdown")
        void shutdown() throws Exception {
            executor.shutdown();

            assertFalse(executor.isRunning());
        }

        @Test
        @DisplayName("ShutdownNow")
        void shutdownNow() {
            // Добавляем долгую задачу
            executor.submit(() -> {
                Thread.sleep(10000);
                return null;
            });

            executor.shutdownNow();

            assertFalse(executor.isRunning());
        }

        @Test
        @DisplayName("Отклонение задач после shutdown")
        void rejectAfterShutdown() {
            executor.shutdown();

            CompletableFuture<Integer> future = executor.submit(() -> 42);

            assertTrue(future.isCompletedExceptionally());
        }

        @Test
        @DisplayName("AwaitTermination")
        void awaitTermination() throws Exception {
            AtomicInteger counter = new AtomicInteger(0);

            for (int i = 0; i < 5; i++) {
                executor.submit(() -> {
                    Thread.sleep(50);
                    counter.incrementAndGet();
                    return null;
                });
            }

            executor.shutdown();
            boolean terminated = executor.awaitTermination(5, TimeUnit.SECONDS);

            assertTrue(terminated);
            assertEquals(5, counter.get());
        }
    }

    @Nested
    @DisplayName("Callback API")
    class CallbackTests {

        @Test
        @DisplayName("Успешный callback")
        void successCallback() throws Exception {
            CountDownLatch latch = new CountDownLatch(1);
            AtomicInteger result = new AtomicInteger(0);

            executor.execute(() -> 42, new AsyncTaskExecutor.TaskCallback<Integer>() {
                @Override
                public void onSuccess(Integer value) {
                    result.set(value);
                    latch.countDown();
                }
            });

            assertTrue(latch.await(1, TimeUnit.SECONDS));
            assertEquals(42, result.get());
        }

        @Test
        @DisplayName("Error callback")
        void errorCallback() throws Exception {
            CountDownLatch latch = new CountDownLatch(1);
            AtomicInteger errorCalled = new AtomicInteger(0);

            executor.execute(() -> {
                throw new RuntimeException("Error");
            }, new AsyncTaskExecutor.TaskCallback<Object>() {
                @Override
                public void onSuccess(Object value) {
                    fail("Should not be called");
                }

                @Override
                public void onError(Throwable error) {
                    errorCalled.incrementAndGet();
                    latch.countDown();
                }
            });

            assertTrue(latch.await(1, TimeUnit.SECONDS));
            assertEquals(1, errorCalled.get());
        }
    }

    @Nested
    @DisplayName("Конкурентность")
    class ConcurrencyTests {

        @Test
        @DisplayName("Параллельное выполнение")
        void parallelExecution() throws Exception {
            int poolSize = 4;
            executor = new AsyncTaskExecutor(poolSize);

            AtomicInteger concurrentCount = new AtomicInteger(0);
            AtomicInteger maxConcurrent = new AtomicInteger(0);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch doneLatch = new CountDownLatch(poolSize);

            for (int i = 0; i < poolSize; i++) {
                executor.submit(() -> {
                    int current = concurrentCount.incrementAndGet();
                    maxConcurrent.updateAndGet(max -> Math.max(max, current));

                    startLatch.await();
                    Thread.sleep(100);

                    concurrentCount.decrementAndGet();
                    doneLatch.countDown();
                    return null;
                });
            }

            Thread.sleep(50);
            startLatch.countDown();
            doneLatch.await(5, TimeUnit.SECONDS);

            // Должны быть запущены параллельно
            assertTrue(maxConcurrent.get() > 1);
        }
    }
}
