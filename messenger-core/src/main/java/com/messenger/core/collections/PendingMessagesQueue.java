package com.messenger.core.collections;

import java.util.ArrayDeque;
import java.util.Deque;

public final class PendingMessagesQueue {
    private final Deque<String> queue = new ArrayDeque<>();

    public void enqueue(String message) {
        if (message != null && !message.isBlank()) {
            queue.addLast(message);
        }
    }

    public String dequeue() {
        return queue.pollFirst();
    }

    public String peek() {
        return queue.peekFirst();
    }

    public int size() {
        return queue.size();
    }

    public boolean isEmpty() {
        return queue.isEmpty();
    }
}
