package com.messenger.server.service;

import com.messenger.server.entity.ChatEntity;
import com.messenger.server.entity.ChatMemberEntity;
import com.messenger.server.entity.ProfileEntity;
import com.messenger.server.entity.UserEntity;
import com.messenger.server.repository.ChatMemberRepository;
import com.messenger.server.repository.ChatRepository;
import com.messenger.server.repository.MessageRepository;
import com.messenger.server.repository.ProfileRepository;
import com.messenger.server.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChatService {

    private final ChatRepository chatRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;

    public ChatService(
            ChatRepository chatRepository,
            ChatMemberRepository chatMemberRepository,
            MessageRepository messageRepository,
            UserRepository userRepository,
            ProfileRepository profileRepository
    ) {
        this.chatRepository = chatRepository;
        this.chatMemberRepository = chatMemberRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
    }

    public record ChatView(Long id, String title, boolean groupChat, String lastMessage) {}

    @Transactional(readOnly = true)
    public List<ChatView> getChatsForUser(Long userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        List<ChatView> result = new ArrayList<>();
        for (ChatEntity chat : chatRepository.findByMemberUserId(userId)) {
            result.add(toView(chat, userId));
        }
        return result;
    }

    @Transactional
    public ChatView openPersonalChat(Long userId, String rawLogin) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        String login = rawLogin == null ? "" : rawLogin.trim();
        if (login.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Введите логин");
        }

        UserEntity target = userRepository.findByLogin(login)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Пользователь не найден"));
        if (target.getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Нельзя добавить самого себя");
        }

        List<ChatEntity> existing = chatRepository.findPersonalBetween(userId, target.getId());
        if (!existing.isEmpty()) {
            return toView(existing.getFirst(), userId);
        }

        ChatEntity chat = new ChatEntity();
        chat.setTitle(target.getLogin());
        chat.setGroupChat(false);
        chat.setLastMessage("");
        ChatEntity saved = chatRepository.save(chat);

        chatMemberRepository.save(new ChatMemberEntity(saved.getId(), userId));
        chatMemberRepository.save(new ChatMemberEntity(saved.getId(), target.getId()));

        return toView(saved, userId);
    }

    @Transactional
    public void deleteChat(Long chatId, Long userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        ChatEntity chat = chatRepository.findById(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Чат не найден"));
        if (!chatMemberRepository.existsByChatIdAndUserId(chatId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к чату");
        }
        messageRepository.deleteByChatId(chatId);
        chatMemberRepository.deleteByChatId(chatId);
        chatRepository.delete(chat);
    }

    private ChatView toView(ChatEntity chat, Long viewerId) {
        return new ChatView(
                chat.getId(),
                resolveTitle(chat, viewerId),
                chat.isGroupChat(),
                chat.getLastMessage()
        );
    }

    private String resolveTitle(ChatEntity chat, Long viewerId) {
        if (chat.isGroupChat()) {
            return chat.getTitle() == null || chat.getTitle().isBlank()
                    ? "Чат #" + chat.getId()
                    : chat.getTitle();
        }
        for (ChatMemberEntity member : chatMemberRepository.findByChatId(chat.getId())) {
            if (member.getUserId().equals(viewerId)) {
                continue;
            }
            UserEntity user = userRepository.findById(member.getUserId()).orElse(null);
            if (user == null) {
                continue;
            }
            String name = profileRepository.findById(user.getId())
                    .map(ProfileEntity::getName)
                    .orElse(null);
            return (name == null || name.isBlank()) ? user.getLogin() : name;
        }
        return "Чат #" + chat.getId();
    }
}
