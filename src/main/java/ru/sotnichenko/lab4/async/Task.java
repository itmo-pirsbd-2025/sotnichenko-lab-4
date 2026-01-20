package ru.sotnichenko.lab4.async;

import java.util.concurrent.Callable;

/** Интерфейс для асинхронных задач. */
@FunctionalInterface
public interface Task<T> extends Callable<T> {

    @Override
    T call() throws Exception;

    static Task<Void> fromRunnable(Runnable runnable) {
        return () -> { runnable.run(); return null; };
    }

    static <T> Task<T> fromCallable(Callable<T> callable) {
        return callable::call;
    }
}
