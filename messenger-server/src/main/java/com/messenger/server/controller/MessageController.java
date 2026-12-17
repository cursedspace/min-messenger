package com.messenger.server.controller;

import com.messenger.server.service.MessageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    public record UpdateMessageRequest(Long userId, String text) {}

    @PutMapping("/{messageId}")
    public ResponseEntity<Void> updateMessage(
            @PathVariable("messageId") Long messageId,
            @RequestBody UpdateMessageRequest req
    ) {
        messageService.updateMessage(
                messageId,
                req == null ? null : req.userId(),
                req == null ? null : req.text()
        );
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{messageId}")
    public ResponseEntity<Void> deleteMessage(
            @PathVariable("messageId") Long messageId,
            @RequestParam("userId") Long userId
    ) {
        messageService.deleteMessage(messageId, userId);
        return ResponseEntity.noContent().build();
    }
}
