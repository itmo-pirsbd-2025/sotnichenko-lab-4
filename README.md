# Лабораторная №4

## Описание

Реализация **асинхронного HTTP сервера** на Java NIO (Non-blocking I/O). Сервер является каркасом для курсовой работы — сервера анализа тональности текста.

Основные компоненты:
- **AsyncHttpServer** — NIO сервер с Selector для неблокирующего I/O
- **Router** — маршрутизация запросов с поддержкой path-параметров
- **AsyncTaskExecutor** — пул потоков для асинхронного выполнения задач
- **JsonParser/JsonBuilder** — парсинг и генерация JSON без внешних зависимостей

## Связь с курсовой работой

Лабораторная работа 4 — это **каркас (фреймворк)**, который курсовая работа использует как Maven-зависимость:

```
Курсовая работа (Sentiment Analysis)
         │
         │ использует
         ▼
┌─────────────────────────────────────┐
│     Лабораторная работа №4          │
│                                     │
│  AsyncHttpServer ← обработка HTTP   │
│  Router ← маршрутизация /api/*      │
│  JsonParser ← парсинг запросов      │
│  AsyncTaskExecutor ← async задачи   │
└─────────────────────────────────────┘
```

## Как запускать

Сборка и запуск сервера:
```shell
mvn clean package
java -jar target/async-server-1.0.0.jar
```

Запуск тестов:
```shell
mvn test
```

Запуск бенчмарков:
```shell
mvn clean package
java -jar target/benchmarks.jar
```

Нагрузочное тестирование (сначала запустить сервер в отдельном терминале):
```shell
# Терминал 1: запуск сервера
java -jar target/async-server-1.0.0.jar

# Терминал 2: нагрузочное тестирование
java -cp "target/classes;target/dependency/*" ru.sotnichenko.lab4.profiling.ProfilingRunner --mode load --threads 10 --requests 10000
```

## Архитектура

### NIO и Selector

Сервер использует неблокирующий I/O с мультиплексированием через Selector:

```java
Selector selector = Selector.open();
ServerSocketChannel serverChannel = ServerSocketChannel.open();
serverChannel.configureBlocking(false);
serverChannel.register(selector, SelectionKey.OP_ACCEPT);

while (running) {
    selector.select();
    for (SelectionKey key : selector.selectedKeys()) {
        if (key.isAcceptable()) handleAccept(key);
        else if (key.isReadable()) handleRead(key);
        else if (key.isWritable()) handleWrite(key);
    }
}
```

### Асинхронные обработчики

```java
public interface RequestHandler {
    CompletableFuture<HttpResponse> handle(HttpRequest request);

    interface SyncHandler {
        HttpResponse handle(HttpRequest request);
    }
}
```

### Маршрутизация с path-параметрами

```java
router.get("/users/{id}", request -> {
    String userId = request.getPathParam("id");
    return HttpResponse.ok("{\"userId\":\"" + userId + "\"}");
});
```

## Результаты тестирования

### Unit и интеграционные тесты

![tests_results.png](./screenshots/tests_results.png)

Покрытие тестами:
- JsonParserTest — парсинг JSON различной сложности
- HttpRequestParserTest — парсинг HTTP/1.1 запросов
- RouterTest — маршрутизация и path-параметры
- AsyncTaskExecutorTest — пул потоков и lifecycle
- ServerIntegrationTest — E2E тесты HTTP запросов

### Бенчмарки (JMH)

![benchmark_results.png](./screenshots/benchmark_results.png)

Результаты бенчмарков:

| Benchmark | Throughput | Units |
|-----------|------------|-------|
| parseSimpleJson | ~4,850 | ops/μs |
| buildSimpleJson | ~5,030 | ops/μs |
| parseSimpleGetRequest | ~0,711 | ops/μs |
| routeGetRequest | ~2,118 | ops/μs |
| routePostRequest | ~4,959 | ops/μs |
| matchSimpleRoute | ~17,667 | ops/μs |

### Нагрузочное тестирование

![profiling_results.png](./screenshots/profiling_results.png)

Результаты ProfilingRunner (10 потоков, 10000 запросов):

```
GET /health:
  Success rate: 100%
  Throughput:   ~16,400 req/sec
  Avg latency:  ~0.6 ms

GET /echo:
  Success rate: 100%
  Throughput:   ~24,500 req/sec
  Avg latency:  ~0.4 ms

POST /echo:
  Success rate: 100%
  Throughput:   ~29,600 req/sec
  Avg latency:  ~0.3 ms
```

## API Эндпоинты

| Метод | Путь | Описание |
|-------|------|----------|
| GET | `/health` | Статус JVM (память, потоки, GC) |
| GET | `/metrics` | Метрики сервера (requests, latency) |
| GET/POST | `/echo` | Тестовый эхо-эндпоинт |

### Пример запроса

```bash
curl http://localhost:8080/health
```

```json
{
  "status": "UP",
  "uptime": {"ms": 12345, "formatted": "00:00:12"},
  "memory": {"heap": {"usedMb": 45, "maxMb": 512}},
  "threads": {"current": 12, "peak": 15}
}
```

## Выводы

1. **Java NIO с Selector** позволяет обрабатывать тысячи соединений в одном потоке без блокировок.

2. **CompletableFuture** обеспечивает удобное API для асинхронной обработки запросов.

3. **Пропускная способность ~16,000-30,000 req/sec** на одной машине достаточна для большинства задач.

4. **Каркас легко расширяется** — курсовая работа добавляет ML-классификаторы поверх этого сервера без изменения базового кода.
