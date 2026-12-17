package com.messenger.core.collections;

import java.util.PriorityQueue;
import java.util.Queue;

public final class PriorityChatQueue {

    public record Entry(long chatId, int priority, String title) implements Comparable<Entry> {
        @Override
        public int compareTo(Entry other) {
            return Integer.compare(other.priority, this.priority);
        }
    }

    private final Queue<Entry> queue = new PriorityQueue<>();

    public void add(long chatId, int priority, String title) {
        queue.add(new Entry(chatId, priority, title));
    }

    public Entry poll() {
        return queue.poll();
    }

    public Entry peek() {
        return queue.peek();
    }

    public int size() {
        return queue.size();
    }

    public boolean isEmpty() {
        return queue.isEmpty();
    }
}
