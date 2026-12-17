package com.messenger.server.controller;

import com.messenger.server.entity.ChatEntity;
import com.messenger.server.entity.MessageEntity;
import com.messenger.server.exception.MessageTooLongException;
import com.messenger.server.repository.ChatRepository;
import com.messenger.server.repository.MessageRepository;
import com.messenger.server.service.ChatService;
import com.messenger.server.service.ReportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/chats")
public class ChatController {

    private final ChatRepository chatRepository;
    private final MessageRepository messageRepository;
    private final ChatService chatService;
    private final ReportService reportService;

    public ChatController(
            ChatRepository chatRepository,
            MessageRepository messageRepository,
            ChatService chatService,
            ReportService reportService
    ) {
        this.chatRepository = chatRepository;
        this.messageRepository = messageRepository;
        this.chatService = chatService;
        this.reportService = reportService;
    }

    public record CreateChatRequest(String title, boolean groupChat) {}

    public record OpenChatRequest(Long userId, String login) {}

    public record SendMessageRequest(Long senderId, String senderName, String text) {}

    public record ChatResponse(Long id, String title, boolean groupChat, String lastMessage) {}

    public record MessageResponse(
            Long id,
            Long chatId,
            Long senderId,
            String senderName,
            String text,
            OffsetDateTime sentAt
    ) {}

    @GetMapping
    public List<ChatResponse> getChats(@RequestParam(value = "userId", required = false) Long userId) {
        if (userId != null) {
            return chatService.getChatsForUser(userId).stream()
                    .map(v -> new ChatResponse(v.id(), v.title(), v.groupChat(), v.lastMessage()))
                    .toList();
        }
        return chatRepository.findAllByOrderByIdAsc().stream()
                .map(c -> new ChatResponse(
                        c.getId(),
                        c.getTitle(),
                        c.isGroupChat(),
                        c.getLastMessage()
                ))
                .toList();
    }

    @PostMapping
    public ResponseEntity<ChatResponse> createChat(@RequestBody CreateChatRequest req) {
        String title = (req == null || req.title() == null || req.title().isBlank())
                ? "Новый чат"
                : req.title().trim();
        boolean isGroup = req != null && req.groupChat();

        ChatEntity entity = new ChatEntity();
        entity.setTitle(title);
        entity.setGroupChat(isGroup);
        entity.setLastMessage("");

        ChatEntity saved = chatRepository.save(entity);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ChatResponse(
                        saved.getId(),
                        saved.getTitle(),
                        saved.isGroupChat(),
                        saved.getLastMessage()
                ));
    }

    @PostMapping("/open")
    public ChatResponse openChat(@RequestBody OpenChatRequest req) {
        ChatService.ChatView view = chatService.openPersonalChat(
                req == null ? null : req.userId(),
                req == null ? null : req.login()
        );
        return new ChatResponse(view.id(), view.title(), view.groupChat(), view.lastMessage());
    }

    @DeleteMapping("/{chatId}")
    public ResponseEntity<Void> deleteChat(
            @PathVariable("chatId") Long chatId,
            @RequestParam("userId") Long userId
    ) {
        chatService.deleteChat(chatId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{chatId}/messages")
    public List<MessageResponse> getMessages(@PathVariable("chatId") Long chatId) {
        ensureChatExists(chatId);
        return messageRepository.findByChatIdOrderBySentAtAsc(chatId).stream()
                .map(m -> new MessageResponse(
                        m.getId(),
                        m.getChatId(),
                        m.getSenderId(),
                        m.getSenderName(),
                        m.getText(),
                        m.getSentAt()
                ))
                .toList();
    }

    @PostMapping("/{chatId}/messages")
    public ResponseEntity<MessageResponse> sendMessage(
            @PathVariable("chatId") Long chatId,
            @RequestBody SendMessageRequest req
    ) {
        ChatEntity chat = ensureChatExists(chatId);
        if (req == null || req.text() == null || req.text().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Сообщение не может быть пустым");
        }

        Long senderId = (req.senderId() == null) ? 1L : req.senderId();
        String senderName = (req.senderName() == null || req.senderName().isBlank())
                ? "demo"
                : req.senderName().trim();
        String text = req.text().trim();
        if (text.length() > 1000) {
            throw new MessageTooLongException("Сообщение не должно быть длиннее 1000 символов");
        }

        MessageEntity msg = new MessageEntity();
        msg.setChatId(chatId);
        msg.setSenderId(senderId);
        msg.setSenderName(senderName);
        msg.setText(text);

        MessageEntity saved = messageRepository.save(msg);

        chat.setLastMessage(preview(text));
        chatRepository.save(chat);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new MessageResponse(
                        saved.getId(),
                        saved.getChatId(),
                        saved.getSenderId(),
                        saved.getSenderName(),
                        saved.getText(),
                        saved.getSentAt()
                ));
    }

    @GetMapping("/{chatId}/report")
    public List<ReportService.SenderCount> getReport(@PathVariable("chatId") Long chatId) {
        ensureChatExists(chatId);
        return reportService.countBySender(chatId);
    }

    @GetMapping("/{chatId}/report.csv")
    public ResponseEntity<String> exportReportCsv(@PathVariable("chatId") Long chatId) {
        ensureChatExists(chatId);
        String csv = reportService.buildCsv(chatId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"chat-" + chatId + "-report.csv\"")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(csv);
    }

    private static String preview(String text) {
        return text.length() <= 20 ? text : text.substring(0, 17) + "...";
    }

    private ChatEntity ensureChatExists(Long chatId) {
        return chatRepository.findById(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Чат не найден: " + chatId));
    }
}
