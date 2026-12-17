package com.messenger.server.controller;

import com.messenger.server.entity.ChatEntity;
import com.messenger.server.entity.MessageEntity;
import com.messenger.server.exception.MessageTooLongException;
import com.messenger.server.repository.ChatRepository;
import com.messenger.server.repository.MessageRepository;
import com.messenger.server.service.ChatService;
import com.messenger.server.service.MessageService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/chats")
public class ChatController {

    private final ChatRepository chatRepository;
    private final MessageRepository messageRepository;
    private final ChatService chatService;
    private final MessageService messageService;

    public ChatController(
            ChatRepository chatRepository,
            MessageRepository messageRepository,
            ChatService chatService,
            MessageService messageService
    ) {
        this.chatRepository = chatRepository;
        this.messageRepository = messageRepository;
        this.chatService = chatService;
        this.messageService = messageService;
    }

    public record CreateChatRequest(String title, boolean groupChat) {}

    public record OpenChatRequest(Long userId, String login) {}

    public record SendMessageRequest(Long senderId, String senderName, String text, Long replyToId) {}

    public record ChatResponse(Long id, String title, boolean groupChat, String lastMessage, long unreadCount, String avatarPath, boolean pinned, boolean typing) {}

    public record PinChatRequest(Long userId, boolean pinned) {}

    public record TypingRequest(Long userId, boolean typing) {}

    public record MessageResponse(
            Long id,
            Long chatId,
            Long senderId,
            String senderName,
            String text,
            OffsetDateTime sentAt,
            Long replyToId,
            String replyToAuthor,
            String replyToText,
            boolean edited,
            boolean read
    ) {}

    @GetMapping
    public List<ChatResponse> getChats(@RequestParam(value = "userId", required = false) Long userId) {
        if (userId != null) {
            return chatService.getChatsForUser(userId).stream()
                    .map(v -> new ChatResponse(v.id(), v.title(), v.groupChat(), v.lastMessage(), v.unreadCount(), v.avatarPath(), v.pinned(), v.typing()))
                    .toList();
        }
        return chatRepository.findAllByOrderByIdAsc().stream()
                .map(c -> new ChatResponse(
                        c.getId(),
                        c.getTitle(),
                        c.isGroupChat(),
                        c.getLastMessage(),
                        0L,
                        "",
                        false,
                        false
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
                        saved.getLastMessage(),
                        0L,
                        "",
                        false,
                        false
                ));
    }

    @PostMapping("/open")
    public ChatResponse openChat(@RequestBody OpenChatRequest req) {
        ChatService.ChatView view = chatService.openPersonalChat(
                req == null ? null : req.userId(),
                req == null ? null : req.login()
        );
        return new ChatResponse(view.id(), view.title(), view.groupChat(), view.lastMessage(), view.unreadCount(), view.avatarPath(), view.pinned(), view.typing());
    }

    @PostMapping("/{chatId}/typing")
    public ResponseEntity<Void> setTyping(
            @PathVariable("chatId") Long chatId,
            @RequestBody TypingRequest req
    ) {
        chatService.recordTyping(chatId, req == null ? null : req.userId(), req != null && req.typing());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{chatId}/pin")
    public ResponseEntity<Void> pinChat(
            @PathVariable("chatId") Long chatId,
            @RequestBody PinChatRequest req
    ) {
        chatService.pinChat(
                chatId,
                req == null ? null : req.userId(),
                req != null && req.pinned()
        );
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{chatId}/hide")
    public ResponseEntity<Void> hideChat(
            @PathVariable("chatId") Long chatId,
            @RequestParam("userId") Long userId
    ) {
        chatService.hideChat(chatId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{chatId}/read")
    public ResponseEntity<Void> markChatRead(
            @PathVariable("chatId") Long chatId,
            @RequestParam("userId") Long userId
    ) {
        chatService.markChatRead(chatId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{chatId}/partner")
    public ChatService.PartnerView getPartnerInfo(
            @PathVariable("chatId") Long chatId,
            @RequestParam("userId") Long userId
    ) {
        return chatService.getPartnerInfo(chatId, userId);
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
        return messageRepository.findByChatIdOrderBySentAtAscIdAsc(chatId).stream()
                .map(ChatController::toResponse)
                .toList();
    }

    @PostMapping("/{chatId}/messages")
    public ResponseEntity<MessageResponse> sendMessage(
            @PathVariable("chatId") Long chatId,
            @RequestBody SendMessageRequest req
    ) {
        MessageEntity saved = messageService.sendMessage(
                chatId,
                req == null ? null : req.senderId(),
                req == null ? null : req.senderName(),
                req == null ? null : req.text(),
                req == null ? null : req.replyToId()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toResponse(saved));
    }

    @GetMapping("/{chatId}/report")
    public List<MessageService.SenderStat> getReport(@PathVariable("chatId") Long chatId) {
        ensureChatExists(chatId);
        return messageService.buildReport(chatId);
    }

    @GetMapping("/{chatId}/report.csv")
    public ResponseEntity<byte[]> downloadReport(@PathVariable("chatId") Long chatId) {
        ensureChatExists(chatId);
        byte[] body = ("\uFEFF" + messageService.exportReportCsv(chatId)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"report-chat-" + chatId + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    private static MessageResponse toResponse(MessageEntity m) {
        return new MessageResponse(
                m.getId(),
                m.getChatId(),
                m.getSenderId(),
                m.getSenderName(),
                m.getText(),
                m.getSentAt(),
                m.getReplyToId(),
                m.getReplyToAuthor(),
                m.getReplyToText(),
                m.isEdited(),
                m.isRead()
        );
    }

    private ChatEntity ensureChatExists(Long chatId) {
        return chatRepository.findById(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Чат не найден: " + chatId));
    }
}
