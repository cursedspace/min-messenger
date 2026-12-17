package com.messenger.core.collections;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class UsersByLoginMap {
    private final Map<String, Long> loginToId = new HashMap<>();

    public void put(String login, Long userId) {
        if (login != null && userId != null) {
            loginToId.put(login.trim().toLowerCase(), userId);
        }
    }

    public Optional<Long> findId(String login) {
        if (login == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(loginToId.get(login.trim().toLowerCase()));
    }

    public boolean remove(String login) {
        return login != null && loginToId.remove(login.trim().toLowerCase()) != null;
    }

    public int size() {
        return loginToId.size();
    }

    public boolean contains(String login) {
        return findId(login).isPresent();
    }
}
