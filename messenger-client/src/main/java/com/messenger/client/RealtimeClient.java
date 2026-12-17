package com.messenger.client;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class RealtimeClient {

    public interface Listener {
        void onConnected();

        void onEvent(String json);
    }

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "realtime-client");
        thread.setDaemon(true);
        return thread;
    });
    private final URI uri;
    private final Listener listener;

    private volatile WebSocket socket;
    private volatile boolean closed;
    private volatile boolean connecting;
    private volatile boolean reconnectScheduled;
    private volatile int attempts;

    public RealtimeClient(Long userId, Listener listener) {
        this.uri = URI.create("ws://localhost:8080/ws?userId=" + userId);
        this.listener = listener;
    }

    public void connect() {
        if (closed || connecting) {
            return;
        }
        connecting = true;
        httpClient.newWebSocketBuilder()
                .buildAsync(uri, new ListenerImpl())
                .whenComplete((webSocket, error) -> {
                    connecting = false;
                    if (closed) {
                        if (webSocket != null) {
                            webSocket.abort();
                        }
                        return;
                    }
                    if (error != null) {
                        socket = null;
                        scheduleReconnect();
                        return;
                    }
                    socket = webSocket;
                    attempts = 0;
                    listener.onConnected();
                });
    }

    public void close() {
        closed = true;
        scheduler.shutdownNow();
        WebSocket current = socket;
        socket = null;
        if (current != null) {
            current.abort();
        }
    }

    private void scheduleReconnect() {
        if (closed || reconnectScheduled) {
            return;
        }
        reconnectScheduled = true;
        long delaySeconds = Math.min(10, 1L << Math.min(attempts, 3));
        attempts++;
        scheduler.schedule(() -> {
            reconnectScheduled = false;
            connect();
        }, delaySeconds, TimeUnit.SECONDS);
    }

    private final class ListenerImpl implements WebSocket.Listener {
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {
            socket = webSocket;
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                String message = buffer.toString();
                buffer.setLength(0);
                try {
                    listener.onEvent(message);
                } catch (Exception ignored) {
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            if (socket == webSocket) {
                socket = null;
            }
            scheduleReconnect();
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            if (socket == webSocket) {
                socket = null;
            }
            scheduleReconnect();
        }
    }
}
