package com.messenger.core.collections;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class MessageHistoryList {
    private final List<String> messages = new ArrayList<>();

    public void add(String text) {
        if (text != null && !text.isBlank()) {
            messages.add(text);
        }
    }

    public boolean remove(String text) {
        return messages.remove(text);
    }

    public List<String> all() {
        return Collections.unmodifiableList(messages);
    }

    public int size() {
        return messages.size();
    }

    public boolean contains(String text) {
        return messages.contains(text);
    }
}
