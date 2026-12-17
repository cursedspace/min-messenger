package com.messenger.core.collections;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

public final class OnlineUsersSet {
    private final Set<String> online = new TreeSet<>();

    public void add(String login) {
        if (login != null && !login.isBlank()) {
            online.add(login.trim());
        }
    }

    public void remove(String login) {
        if (login != null) {
            online.remove(login.trim());
        }
    }

    public boolean isOnline(String login) {
        return login != null && online.contains(login.trim());
    }

    public Set<String> sorted() {
        return Collections.unmodifiableSet(online);
    }

    public int size() {
        return online.size();
    }
}
