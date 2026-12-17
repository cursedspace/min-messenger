package com.messenger.server.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.messenger.server.entity.MessageEntity;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class RealtimeService {

    private final RealtimeWebSocketHandler handler;
    private final ObjectMapper objectMapper;

    public RealtimeService(RealtimeWebSocketHandler handler, ObjectMapper objectMapper) {
        this.handler = handler;
        this.objectMapper = objectMapper;
    }

    public void sendEventToUsers(Collection<Long> userIds, String type, Map<String, Object> fields) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", type);
        if (fields != null) {
            payload.putAll(fields);
        }
        try {
            handler.sendToUsers(userIds, objectMapper.writeValueAsString(payload));
        } catch (Exception ignored) {
        }
    }

    public Map<String, Object> chatPayload(ChatService.ChatView view) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", view.id());
        map.put("title", view.title());
        map.put("groupChat", view.groupChat());
        map.put("lastMessage", view.lastMessage());
        map.put("unreadCount", view.unreadCount());
        map.put("avatarPath", view.avatarPath());
        map.put("pinned", view.pinned());
        map.put("typing", view.typing());
        return map;
    }

    public Map<String, Object> messagePayload(MessageEntity m) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", m.getId());
        map.put("chatId", m.getChatId());
        map.put("senderId", m.getSenderId());
        map.put("senderName", m.getSenderName());
        map.put("text", m.getText());
        map.put("sentAt", m.getSentAt() == null ? null : m.getSentAt().toString());
        map.put("replyToId", m.getReplyToId());
        map.put("replyToAuthor", m.getReplyToAuthor());
        map.put("replyToText", m.getReplyToText());
        map.put("edited", m.isEdited());
        map.put("read", m.isRead());
        return map;
    }
}
