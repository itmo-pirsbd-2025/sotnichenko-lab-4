package ru.sotnichenko.lab4.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Конфигурация сервера. */
public class ServerConfig {

    private static final int DEFAULT_PORT = 8080;
    private static final String DEFAULT_HOST = "0.0.0.0";
    private static final int DEFAULT_WORKER_THREADS = Runtime.getRuntime().availableProcessors();
    private static final int DEFAULT_IO_THREADS = 1;
    private static final int DEFAULT_QUEUE_CAPACITY = 10000;
    private static final int DEFAULT_READ_BUFFER_SIZE = 8192;
    private static final int DEFAULT_WRITE_BUFFER_SIZE = 8192;
    private static final long DEFAULT_KEEP_ALIVE_TIMEOUT_MS = 60000;
    private static final long DEFAULT_REQUEST_TIMEOUT_MS = 30000;
    private static final int DEFAULT_MAX_REQUEST_SIZE = 10 * 1024 * 1024;

    private int port = DEFAULT_PORT;
    private String host = DEFAULT_HOST;
    private int workerThreads = DEFAULT_WORKER_THREADS;
    private int ioThreads = DEFAULT_IO_THREADS;
    private int queueCapacity = DEFAULT_QUEUE_CAPACITY;
    private int readBufferSize = DEFAULT_READ_BUFFER_SIZE;
    private int writeBufferSize = DEFAULT_WRITE_BUFFER_SIZE;
    private long keepAliveTimeoutMs = DEFAULT_KEEP_ALIVE_TIMEOUT_MS;
    private long requestTimeoutMs = DEFAULT_REQUEST_TIMEOUT_MS;
    private int maxRequestSize = DEFAULT_MAX_REQUEST_SIZE;
    private boolean tcpNoDelay = true;
    private boolean reuseAddress = true;

    public ServerConfig() {}

    public ServerConfig loadFromFile(Path path) throws IOException {
        Properties props = new Properties();
        try (InputStream is = Files.newInputStream(path)) { props.load(is); }
        return loadFromProperties(props);
    }

    public ServerConfig loadFromResource(String resourceName) {
        Properties props = new Properties();
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(resourceName)) {
            if (is != null) { props.load(is); loadFromProperties(props); }
        } catch (IOException e) { }
        return this;
    }

    public ServerConfig loadFromProperties(Properties props) {
        this.port = getInt(props, "server.port", port);
        this.host = props.getProperty("server.host", host);
        this.workerThreads = getInt(props, "server.workers", workerThreads);
        this.ioThreads = getInt(props, "server.ioThreads", ioThreads);
        this.queueCapacity = getInt(props, "server.queueCapacity", queueCapacity);
        this.readBufferSize = getInt(props, "server.readBufferSize", readBufferSize);
        this.writeBufferSize = getInt(props, "server.writeBufferSize", writeBufferSize);
        this.keepAliveTimeoutMs = getLong(props, "server.keepAliveTimeoutMs", keepAliveTimeoutMs);
        this.requestTimeoutMs = getLong(props, "server.requestTimeoutMs", requestTimeoutMs);
        this.maxRequestSize = getInt(props, "server.maxRequestSize", maxRequestSize);
        this.tcpNoDelay = getBoolean(props, "server.tcpNoDelay", tcpNoDelay);
        this.reuseAddress = getBoolean(props, "server.reuseAddress", reuseAddress);
        return this;
    }

    public ServerConfig loadFromEnv() {
        this.port = getEnvInt("SERVER_PORT", port);
        this.host = getEnvString("SERVER_HOST", host);
        this.workerThreads = getEnvInt("SERVER_WORKERS", workerThreads);
        this.ioThreads = getEnvInt("SERVER_IO_THREADS", ioThreads);
        this.queueCapacity = getEnvInt("SERVER_QUEUE_CAPACITY", queueCapacity);
        this.readBufferSize = getEnvInt("SERVER_READ_BUFFER_SIZE", readBufferSize);
        this.writeBufferSize = getEnvInt("SERVER_WRITE_BUFFER_SIZE", writeBufferSize);
        this.keepAliveTimeoutMs = getEnvLong("SERVER_KEEP_ALIVE_TIMEOUT", keepAliveTimeoutMs);
        this.requestTimeoutMs = getEnvLong("SERVER_REQUEST_TIMEOUT", requestTimeoutMs);
        this.maxRequestSize = getEnvInt("SERVER_MAX_REQUEST_SIZE", maxRequestSize);
        this.tcpNoDelay = getEnvBoolean("SERVER_TCP_NO_DELAY", tcpNoDelay);
        this.reuseAddress = getEnvBoolean("SERVER_REUSE_ADDRESS", reuseAddress);
        return this;
    }

    public int getPort() { return port; }
    public String getHost() { return host; }
    public int getWorkerThreads() { return workerThreads; }
    public int getIoThreads() { return ioThreads; }
    public int getQueueCapacity() { return queueCapacity; }
    public int getReadBufferSize() { return readBufferSize; }
    public int getWriteBufferSize() { return writeBufferSize; }
    public long getKeepAliveTimeoutMs() { return keepAliveTimeoutMs; }
    public long getRequestTimeoutMs() { return requestTimeoutMs; }
    public int getMaxRequestSize() { return maxRequestSize; }
    public boolean isTcpNoDelay() { return tcpNoDelay; }
    public boolean isReuseAddress() { return reuseAddress; }

    public ServerConfig port(int port) { this.port = port; return this; }
    public ServerConfig host(String host) { this.host = host; return this; }
    public ServerConfig workerThreads(int workerThreads) { this.workerThreads = workerThreads; return this; }
    public ServerConfig ioThreads(int ioThreads) { this.ioThreads = ioThreads; return this; }
    public ServerConfig queueCapacity(int queueCapacity) { this.queueCapacity = queueCapacity; return this; }
    public ServerConfig readBufferSize(int readBufferSize) { this.readBufferSize = readBufferSize; return this; }
    public ServerConfig writeBufferSize(int writeBufferSize) { this.writeBufferSize = writeBufferSize; return this; }
    public ServerConfig keepAliveTimeoutMs(long keepAliveTimeoutMs) { this.keepAliveTimeoutMs = keepAliveTimeoutMs; return this; }
    public ServerConfig requestTimeoutMs(long requestTimeoutMs) { this.requestTimeoutMs = requestTimeoutMs; return this; }
    public ServerConfig maxRequestSize(int maxRequestSize) { this.maxRequestSize = maxRequestSize; return this; }
    public ServerConfig tcpNoDelay(boolean tcpNoDelay) { this.tcpNoDelay = tcpNoDelay; return this; }
    public ServerConfig reuseAddress(boolean reuseAddress) { this.reuseAddress = reuseAddress; return this; }

    private int getInt(Properties props, String key, int def) {
        String v = props.getProperty(key);
        if (v != null) try { return Integer.parseInt(v.trim()); } catch (NumberFormatException e) { }
        return def;
    }

    private long getLong(Properties props, String key, long def) {
        String v = props.getProperty(key);
        if (v != null) try { return Long.parseLong(v.trim()); } catch (NumberFormatException e) { }
        return def;
    }

    private boolean getBoolean(Properties props, String key, boolean def) {
        String v = props.getProperty(key);
        return v != null ? Boolean.parseBoolean(v.trim()) : def;
    }

    private int getEnvInt(String name, int def) {
        String v = System.getenv(name);
        if (v != null) try { return Integer.parseInt(v.trim()); } catch (NumberFormatException e) { }
        return def;
    }

    private long getEnvLong(String name, long def) {
        String v = System.getenv(name);
        if (v != null) try { return Long.parseLong(v.trim()); } catch (NumberFormatException e) { }
        return def;
    }

    private String getEnvString(String name, String def) {
        String v = System.getenv(name);
        return v != null ? v : def;
    }

    private boolean getEnvBoolean(String name, boolean def) {
        String v = System.getenv(name);
        return v != null ? Boolean.parseBoolean(v.trim()) : def;
    }

    @Override
    public String toString() {
        return "ServerConfig{port=" + port + ", host='" + host + "', workerThreads=" + workerThreads +
                ", ioThreads=" + ioThreads + ", queueCapacity=" + queueCapacity + '}';
    }
}
