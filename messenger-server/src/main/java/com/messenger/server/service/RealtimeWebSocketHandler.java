package com.messenger.server.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.messenger.server.entity.ProfileEntity;
import com.messenger.server.repository.ProfileRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RealtimeWebSocketHandler extends TextWebSocketHandler {

    private final Map<Long, Set<WebSocketSession>> sessionsByUser = new ConcurrentHashMap<>();
    private final Map<String, Long> userBySession = new ConcurrentHashMap<>();
    private final ProfileRepository profileRepository;
    private final ObjectMapper objectMapper;

    public RealtimeWebSocketHandler(ProfileRepository profileRepository, ObjectMapper objectMapper) {
        this.profileRepository = profileRepository;
        this.objectMapper = objectMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void resetPresenceOnStartup() {
        profileRepository.resetAllOnline();
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long userId = extractUserId(session);
        if (userId == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        userBySession.put(session.getId(), userId);
        Set<WebSocketSession> sessions = sessionsByUser.computeIfAbsent(userId, key -> ConcurrentHashMap.newKeySet());
        boolean wasEmpty = sessions.isEmpty();
        sessions.add(session);
        if (wasEmpty) {
            updatePresence(userId, true);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = removeSession(session);
        if (userId != null) {
            updatePresence(userId, false);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        Long userId = removeSession(session);
        if (userId != null) {
            updatePresence(userId, false);
        }
        try {
            session.close(CloseStatus.SERVER_ERROR);
        } catch (Exception ignored) {
        }
    }

    public void sendToUsers(Collection<Long> userIds, String json) {
        for (Long userId : userIds) {
            if (userId != null) {
                sendToUser(userId, json);
            }
        }
    }

    public void sendToAll(String json) {
        List<Long> userIds = new ArrayList<>(sessionsByUser.keySet());
        for (Long userId : userIds) {
            sendToUser(userId, json);
        }
    }

    public void sendToUser(Long userId, String json) {
        Set<WebSocketSession> sessions = sessionsByUser.get(userId);
        if (sessions == null) {
            return;
        }
        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                Long removed = removeSession(session);
                if (removed != null) {
                    updatePresence(removed, false);
                }
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(new TextMessage(json));
                }
            } catch (Exception e) {
                Long removed = removeSession(session);
                if (removed != null) {
                    updatePresence(removed, false);
                }
                try {
                    session.close(CloseStatus.SERVER_ERROR);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void updatePresence(Long userId, boolean online) {
        ProfileEntity profile = profileRepository.findById(userId).orElse(null);
        OffsetDateTime now = OffsetDateTime.now();
        boolean hideActivity = profile != null && profile.isHideActivity();
        if (profile != null) {
            profile.setOnline(online);
            profile.setLastActive(now);
            profileRepository.save(profile);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "presence");
        payload.put("userId", userId);
        payload.put("online", online);
        payload.put("lastActive", (online || !hideActivity) ? now.toString() : null);
        payload.put("hideActivity", hideActivity);
        try {
            sendToAll(objectMapper.writeValueAsString(payload));
        } catch (Exception ignored) {
        }
    }

    private Long removeSession(WebSocketSession session) {
        Long userId = userBySession.remove(session.getId());
        if (userId == null) {
            return null;
        }
        Set<WebSocketSession> sessions = sessionsByUser.get(userId);
        if (sessions == null) {
            return null;
        }
        sessions.remove(session);
        if (sessions.isEmpty()) {
            sessionsByUser.remove(userId, sessions);
            return userId;
        }
        return null;
    }

    private static Long extractUserId(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null || uri.getQuery() == null) {
            return null;
        }
        for (String part : uri.getQuery().split("&")) {
            String[] pair = part.split("=", 2);
            if (pair.length == 2 && pair[0].equals("userId")) {
                try {
                    return Long.parseLong(pair[1]);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }
}
