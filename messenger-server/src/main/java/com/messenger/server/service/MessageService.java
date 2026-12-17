package com.messenger.server.service;

import com.messenger.server.entity.ChatEntity;
import com.messenger.server.entity.MessageEntity;
import com.messenger.server.exception.MessageTooLongException;
import com.messenger.server.repository.ChatRepository;
import com.messenger.server.repository.MessageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ChatRepository chatRepository;
    private final ChatService chatService;
    private final TypingService typingService;

    public MessageService(
            MessageRepository messageRepository,
            ChatRepository chatRepository,
            ChatService chatService,
            TypingService typingService
    ) {
        this.messageRepository = messageRepository;
        this.chatRepository = chatRepository;
        this.chatService = chatService;
        this.typingService = typingService;
    }

    public record SenderStat(String senderName, long count, double percent) {}

    @Transactional
    public MessageEntity sendMessage(Long chatId, Long senderId, String senderName, String rawText, Long replyToId) {
        ChatEntity chat = chatRepository.findById(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Чат не найден: " + chatId));
        if (rawText == null || rawText.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Сообщение не может быть пустым");
        }
        Long actualSenderId = senderId == null ? 1L : senderId;
        String actualSenderName = senderName == null || senderName.isBlank() ? "demo" : senderName.trim();
        String text = rawText.trim();
        if (text.length() > 1000) {
            throw new MessageTooLongException("Сообщение не должно быть длиннее 1000 символов");
        }

        MessageEntity msg = new MessageEntity();
        msg.setChatId(chatId);
        msg.setSenderId(actualSenderId);
        msg.setSenderName(actualSenderName);
        msg.setText(text);

        if (replyToId != null) {
            MessageEntity reply = messageRepository.findById(replyToId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Сообщение для ответа не найдено"));
            if (!reply.getChatId().equals(chatId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Нельзя ответить на сообщение из другого чата");
            }
            msg.setReplyToId(reply.getId());
            msg.setReplyToAuthor(reply.getSenderName());
            msg.setReplyToText(reply.getText());
        }

        MessageEntity saved = messageRepository.save(msg);
        typingService.clear(chatId, actualSenderId);
        chat.setLastMessage(preview(text));
        chat.setLastMessageAt(saved.getSentAt());
        chatRepository.save(chat);
        chatService.unhideChatMembers(chatId);
        chatService.publishMessageEvent("message.created", saved);
        return saved;
    }

    @Transactional
    public void updateMessage(Long messageId, Long userId, String rawText) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        MessageEntity message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Сообщение не найдено"));
        if (!message.getSenderId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Можно изменять только свои сообщения");
        }
        String text = rawText == null ? "" : rawText.trim();
        if (text.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Сообщение не может быть пустым");
        }
        if (text.length() > 1000) {
            throw new MessageTooLongException("Сообщение не должно быть длиннее 1000 символов");
        }
        message.setText(text);
        message.setEdited(true);
        messageRepository.save(message);
        refreshChatPreview(message.getChatId());
        chatService.publishMessageEvent("message.updated", message);
    }

    @Transactional
    public void deleteMessage(Long messageId, Long userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        MessageEntity message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Сообщение не найдено"));
        if (!message.getSenderId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Можно удалять только свои сообщения");
        }
        Long chatId = message.getChatId();
        messageRepository.delete(message);
        messageRepository.flush();
        refreshChatPreview(chatId);
        chatService.publishMessageDeleted(chatId, messageId);
    }

    @Transactional(readOnly = true)
    public List<SenderStat> buildReport(Long chatId) {
        List<MessageEntity> messages = messageRepository.findByChatIdOrderBySentAtAscIdAsc(chatId);
        long total = messages.size();
        Map<String, Long> bySender = messages.stream()
                .collect(Collectors.groupingBy(
                        m -> m.getSenderName() == null || m.getSenderName().isBlank() ? "user" : m.getSenderName(),
                        Collectors.counting()
                ));
        return bySender.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Long>>comparingLong(Map.Entry::getValue)
                        .reversed()
                        .thenComparing(Map.Entry::getKey))
                .map(entry -> new SenderStat(
                        entry.getKey(),
                        entry.getValue(),
                        total == 0 ? 0.0 : Math.round(entry.getValue() * 1000.0 / total) / 10.0
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public String exportReportCsv(Long chatId) {
        StringBuilder csv = new StringBuilder();
        csv.append("Отправитель,Сообщений,Доля %\n");
        for (SenderStat row : buildReport(chatId)) {
            csv.append(csvEscape(row.senderName()))
                    .append(',')
                    .append(row.count())
                    .append(',')
                    .append(String.format(Locale.ROOT, "%.1f", row.percent()))
                    .append('\n');
        }
        return csv.toString();
    }

    private static String csvEscape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private void refreshChatPreview(Long chatId) {
        ChatEntity chat = chatRepository.findById(chatId).orElse(null);
        if (chat == null) {
            return;
        }
        List<MessageEntity> messages = messageRepository.findByChatIdOrderBySentAtAscIdAsc(chatId);
        if (messages.isEmpty()) {
            chat.setLastMessage("");
            chat.setLastMessageAt(null);
        } else {
            MessageEntity last = messages.getLast();
            chat.setLastMessage(preview(last.getText()));
            chat.setLastMessageAt(last.getSentAt());
        }
        chatRepository.save(chat);
    }

    public static String preview(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 20 ? text : text.substring(0, 17) + "...";
    }
}
