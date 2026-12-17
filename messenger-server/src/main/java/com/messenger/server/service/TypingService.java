package com.messenger.server.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TypingService {
    private static final long TYPING_TTL_MS = 4000L;

    private final Map<String, Long> typing = new ConcurrentHashMap<>();

    public void updateTyping(long chatId, long userId, boolean typingNow) {
        String key = chatId + ":" + userId;
        if (typingNow) {
            typing.put(key, System.currentTimeMillis() + TYPING_TTL_MS);
        } else {
            typing.remove(key);
        }
    }

    public void clear(long chatId, long userId) {
        typing.remove(chatId + ":" + userId);
    }

    public boolean isTyping(long chatId, long userId) {
        String key = chatId + ":" + userId;
        Long until = typing.get(key);
        if (until == null) {
            return false;
        }
        if (until < System.currentTimeMillis()) {
            typing.remove(key);
            return false;
        }
        return true;
    }
}
