package ru.sotnichenko.lab4.server;

import ru.sotnichenko.lab4.async.AsyncTaskExecutor;
import ru.sotnichenko.lab4.config.ServerConfig;
import ru.sotnichenko.lab4.metrics.ServerMetrics;
import ru.sotnichenko.lab4.routing.Router;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** Асинхронный HTTP-сервер на Java NIO с Selector. */
public class AsyncHttpServer {

    private final ServerConfig config;
    private final Router router;
    private final ServerMetrics metrics;
    private final AsyncTaskExecutor executor;
    private final HttpRequestParser parser;

    private ServerSocketChannel serverChannel;
    private Selector selector;
    private final AtomicBoolean running;
    private final Map<SocketChannel, ConnectionState> connections;

    private Thread selectorThread;

    public AsyncHttpServer(ServerConfig config, Router router) {
        this.config = config;
        this.router = router;
        this.metrics = new ServerMetrics();
        this.executor = new AsyncTaskExecutor(
                "HttpWorker",
                config.getWorkerThreads(),
                config.getWorkerThreads() * 2,
                60000,
                config.getQueueCapacity()
        );
        this.parser = new HttpRequestParser();
        this.running = new AtomicBoolean(false);
        this.connections = new ConcurrentHashMap<>();
    }

    /** Запускает сервер. */
    public void start() throws IOException {
        if (running.getAndSet(true)) {
            throw new IllegalStateException("Server is already running");
        }

        serverChannel = ServerSocketChannel.open();
        serverChannel.configureBlocking(false);
        serverChannel.socket().setReuseAddress(config.isReuseAddress());
        serverChannel.bind(new InetSocketAddress(config.getHost(), config.getPort()));

        selector = Selector.open();
        serverChannel.register(selector, SelectionKey.OP_ACCEPT);

        selectorThread = new Thread(this::selectorLoop, "NIO-Selector");
        selectorThread.start();

        System.out.println("Server started on " + config.getHost() + ":" + config.getPort());
    }

    /** Главный цикл обработки событий. */
    private void selectorLoop() {
        while (running.get()) {
            try {
                int readyCount = selector.select(100);

                if (readyCount == 0) {
                    checkConnectionTimeouts();
                    continue;
                }

                Set<SelectionKey> selectedKeys = selector.selectedKeys();
                Iterator<SelectionKey> iterator = selectedKeys.iterator();

                while (iterator.hasNext()) {
                    SelectionKey key = iterator.next();
                    iterator.remove();

                    try {
                        if (!key.isValid()) continue;

                        if (key.isAcceptable()) {
                            accept(key);
                        } else if (key.isReadable()) {
                            read(key);
                        } else if (key.isWritable()) {
                            write(key);
                        }
                    } catch (CancelledKeyException | IOException e) {
                        closeConnection(key);
                    }
                }
            } catch (IOException e) {
                if (running.get()) {
                    System.err.println("Selector error: " + e.getMessage());
                }
            }
        }
    }

    /** Принимает новое соединение. */
    private void accept(SelectionKey key) throws IOException {
        ServerSocketChannel serverChannel = (ServerSocketChannel) key.channel();
        SocketChannel clientChannel = serverChannel.accept();

        if (clientChannel != null) {
            clientChannel.configureBlocking(false);
            clientChannel.socket().setTcpNoDelay(config.isTcpNoDelay());

            SelectionKey clientKey = clientChannel.register(selector, SelectionKey.OP_READ);
            ConnectionState state = new ConnectionState(config.getReadBufferSize());
            connections.put(clientChannel, state);
            clientKey.attach(state);

            metrics.recordConnectionOpened();
        }
    }

    /** Читает данные из канала. */
    private void read(SelectionKey key) throws IOException {
        SocketChannel channel = (SocketChannel) key.channel();
        ConnectionState state = (ConnectionState) key.attachment();

        if (state == null) {
            closeConnection(key);
            return;
        }

        ByteBuffer buffer = state.getReadBuffer();
        int bytesRead;

        try {
            bytesRead = channel.read(buffer);
        } catch (IOException e) {
            closeConnection(key);
            return;
        }

        if (bytesRead == -1) {
            closeConnection(key);
            return;
        }

        if (bytesRead > 0) {
            metrics.recordBytesReceived(bytesRead);
            state.updateLastActivity();

            buffer.flip();
            HttpRequestParser.ParseResult result = parser.parse(buffer);

            if (result.isComplete()) {
                HttpRequest request = result.getRequest();
                processRequest(key, channel, state, request);

                int consumed = result.getBytesConsumed();
                buffer.position(consumed);
                buffer.compact();
            } else if (result.hasError()) {
                sendErrorResponse(key, channel, state, HttpResponse.badRequest(result.getError()));
            } else {
                buffer.position(buffer.limit());
                buffer.limit(buffer.capacity());
            }
        }
    }

    /** Обрабатывает HTTP-запрос асинхронно. */
    private void processRequest(SelectionKey key, SocketChannel channel,
                                 ConnectionState state, HttpRequest request) {
        long startTime = metrics.recordRequestStart();
        key.interestOps(0);

        executor.submit(() -> {
            try {
                return router.route(request).join();
            } catch (Exception e) {
                return HttpResponse.internalError(e.getMessage());
            }
        }).whenComplete((response, error) -> {
            boolean success = true;

            if (error != null) {
                response = HttpResponse.internalError(error.getMessage());
                success = false;
            }

            metrics.recordRequestEnd(startTime, success);

            byte[] responseBytes = response.toBytes();
            state.setWriteBuffer(ByteBuffer.wrap(responseBytes));

            selector.wakeup();
            try {
                if (key.isValid()) {
                    key.interestOps(SelectionKey.OP_WRITE);
                }
            } catch (CancelledKeyException e) {
                closeConnection(channel);
            }
        });
    }

    /** Записывает данные в канал. */
    private void write(SelectionKey key) throws IOException {
        SocketChannel channel = (SocketChannel) key.channel();
        ConnectionState state = (ConnectionState) key.attachment();

        if (state == null) {
            closeConnection(key);
            return;
        }

        ByteBuffer buffer = state.getWriteBuffer();

        if (buffer != null && buffer.hasRemaining()) {
            int bytesWritten = channel.write(buffer);
            metrics.recordBytesSent(bytesWritten);

            if (!buffer.hasRemaining()) {
                state.clearWriteBuffer();

                if (state.shouldKeepAlive()) {
                    key.interestOps(SelectionKey.OP_READ);
                    state.getReadBuffer().clear();
                } else {
                    closeConnection(key);
                }
            }
        }
    }

    private void sendErrorResponse(SelectionKey key, SocketChannel channel,
                                    ConnectionState state, HttpResponse response) {
        byte[] responseBytes = response.toBytes();
        state.setWriteBuffer(ByteBuffer.wrap(responseBytes));
        key.interestOps(SelectionKey.OP_WRITE);
    }

    private void checkConnectionTimeouts() {
        long now = System.currentTimeMillis();
        long timeout = config.getKeepAliveTimeoutMs();

        for (Map.Entry<SocketChannel, ConnectionState> entry : connections.entrySet()) {
            if (now - entry.getValue().getLastActivity() > timeout) {
                closeConnection(entry.getKey());
            }
        }
    }

    private void closeConnection(SelectionKey key) {
        if (key == null) return;

        Channel channel = key.channel();
        if (channel instanceof SocketChannel) {
            closeConnection((SocketChannel) channel);
        }
        key.cancel();
    }

    private void closeConnection(SocketChannel channel) {
        if (channel == null) return;

        connections.remove(channel);
        metrics.recordConnectionClosed();

        try {
            channel.close();
        } catch (IOException e) {
            // ignore
        }
    }

    /** Останавливает сервер. */
    public void stop() {
        if (!running.getAndSet(false)) {
            return;
        }

        System.out.println("Stopping server...");

        for (SocketChannel channel : connections.keySet()) {
            closeConnection(channel);
        }

        executor.shutdown();

        try {
            if (selector != null) {
                selector.wakeup();
                selector.close();
            }
            if (serverChannel != null) {
                serverChannel.close();
            }
        } catch (IOException e) {
            // ignore
        }

        if (selectorThread != null) {
            try {
                selectorThread.join(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        System.out.println("Server stopped");
    }

    public boolean isRunning() {
        return running.get();
    }

    public ServerMetrics getMetrics() {
        return metrics;
    }

    public ServerConfig getConfig() {
        return config;
    }

    public Router getRouter() {
        return router;
    }

    public int getActiveConnections() {
        return connections.size();
    }

    /** Состояние соединения. */
    private static class ConnectionState {
        private final ByteBuffer readBuffer;
        private ByteBuffer writeBuffer;
        private long lastActivity;
        private boolean keepAlive;

        ConnectionState(int bufferSize) {
            this.readBuffer = ByteBuffer.allocate(bufferSize);
            this.lastActivity = System.currentTimeMillis();
            this.keepAlive = true;
        }

        ByteBuffer getReadBuffer() { return readBuffer; }
        ByteBuffer getWriteBuffer() { return writeBuffer; }
        void setWriteBuffer(ByteBuffer buffer) { this.writeBuffer = buffer; }
        void clearWriteBuffer() { this.writeBuffer = null; }
        long getLastActivity() { return lastActivity; }
        void updateLastActivity() { this.lastActivity = System.currentTimeMillis(); }
        boolean shouldKeepAlive() { return keepAlive; }
    }
}
