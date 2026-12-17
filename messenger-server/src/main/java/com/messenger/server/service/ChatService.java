package com.messenger.server.service;

import com.messenger.server.entity.ChatEntity;
import com.messenger.server.entity.ChatMemberEntity;
import com.messenger.server.entity.MessageEntity;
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

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ChatService {

    private final ChatRepository chatRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final TypingService typingService;
    private final RealtimeService realtimeService;

    public ChatService(
            ChatRepository chatRepository,
            ChatMemberRepository chatMemberRepository,
            MessageRepository messageRepository,
            UserRepository userRepository,
            ProfileRepository profileRepository,
            TypingService typingService,
            RealtimeService realtimeService
    ) {
        this.chatRepository = chatRepository;
        this.chatMemberRepository = chatMemberRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.typingService = typingService;
        this.realtimeService = realtimeService;
    }

    public record ChatView(
            Long id,
            String title,
            boolean groupChat,
            String lastMessage,
            long unreadCount,
            String avatarPath,
            boolean pinned,
            OffsetDateTime lastMessageAt,
            OffsetDateTime pinnedAt,
            boolean typing
    ) {}

    public record PartnerView(
            Long userId,
            String login,
            String name,
            String phone,
            String description,
            String avatarPath,
            boolean online,
            OffsetDateTime lastActive,
            boolean hideActivity
    ) {}

    @Transactional(readOnly = true)
    public PartnerView getPartnerInfo(Long chatId, Long viewerId) {
        if (viewerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        ChatEntity chat = chatRepository.findById(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Чат не найден"));
        if (chat.isGroupChat()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Информация доступна только для личного чата");
        }

        Long partnerId = null;
        boolean viewerIsMember = false;
        for (ChatMemberEntity member : chatMemberRepository.findByChatId(chatId)) {
            if (member.getUserId().equals(viewerId)) {
                viewerIsMember = true;
            } else {
                partnerId = member.getUserId();
            }
        }
        if (!viewerIsMember) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к чату");
        }
        if (partnerId == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Собеседник не найден");
        }

        UserEntity user = userRepository.findById(partnerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Пользователь не найден"));
        ProfileEntity profile = profileRepository.findById(partnerId).orElse(null);
        String name = profile == null || profile.getName() == null || profile.getName().isBlank()
                ? user.getLogin()
                : profile.getName();
        String phone = profile == null || profile.getPhone() == null ? "" : profile.getPhone();
        String description = profile == null || profile.getDescription() == null ? "" : profile.getDescription();
        String avatarPath = profile == null || profile.getAvatarPath() == null ? "" : profile.getAvatarPath();
        boolean online = profile != null && profile.isOnline();
        OffsetDateTime lastActive = profile == null ? null : profile.getLastActive();
        boolean hideActivity = profile != null && profile.isHideActivity();
        return new PartnerView(user.getId(), user.getLogin(), name, phone, description, avatarPath,
                online, lastActive, hideActivity);
    }

    @Transactional(readOnly = true)
    public List<ChatView> getChatsForUser(Long userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        List<ChatView> result = new ArrayList<>();
        for (ChatEntity chat : chatRepository.findByMemberUserId(userId)) {
            ChatMemberEntity member = chatMemberRepository.findByChatIdAndUserId(chat.getId(), userId).orElse(null);
            if (member == null || member.isHidden()) {
                continue;
            }
            result.add(toView(chat, userId, member));
        }
        Comparator<ChatView> comparator = (a, b) -> {
            if (a.pinned() != b.pinned()) {
                return a.pinned() ? -1 : 1;
            }
            OffsetDateTime ta = a.pinned() ? a.pinnedAt() : a.lastMessageAt();
            OffsetDateTime tb = b.pinned() ? b.pinnedAt() : b.lastMessageAt();
            if (ta == null && tb == null) {
                return Long.compare(b.id(), a.id());
            }
            if (ta == null) {
                return 1;
            }
            if (tb == null) {
                return -1;
            }
            int cmp = tb.compareTo(ta);
            return cmp != 0 ? cmp : Long.compare(b.id(), a.id());
        };
        result.sort(comparator);
        return result;
    }

    @Transactional
    public void pinChat(Long chatId, Long userId, boolean pinned) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        ChatEntity chat = chatRepository.findById(chatId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Чат не найден"));
        ChatMemberEntity member = chatMemberRepository.findByChatIdAndUserId(chat.getId(), userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к чату"));
        if (pinned) {
            if (!member.isPinned() && chatMemberRepository.countByUserIdAndPinnedTrue(userId) >= 5) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Можно закрепить не более 5 чатов");
            }
            member.setPinned(true);
            member.setPinnedAt(OffsetDateTime.now());
        } else {
            member.setPinned(false);
            member.setPinnedAt(null);
        }
        member.setHidden(false);
        chatMemberRepository.save(member);
        publishChatsForChat(chatId);
    }

    @Transactional
    public void hideChat(Long chatId, Long userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        if (!chatRepository.existsById(chatId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Чат не найден");
        }
        ChatMemberEntity member = chatMemberRepository.findByChatIdAndUserId(chatId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к чату"));
        member.setHidden(true);
        member.setPinned(false);
        member.setPinnedAt(null);
        chatMemberRepository.save(member);
        publishChatsForUsers(List.of(userId));
    }

    @Transactional
    public void unhideChatMembers(Long chatId) {
        chatMemberRepository.unhideAll(chatId);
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
            ChatEntity found = existing.getFirst();
            ChatMemberEntity member = chatMemberRepository.findByChatIdAndUserId(found.getId(), userId).orElse(null);
            if (member != null && member.isHidden()) {
                member.setHidden(false);
                chatMemberRepository.save(member);
            }
            publishChatsForChat(found.getId());
            return toView(found, userId, member);
        }

        ChatEntity chat = new ChatEntity();
        chat.setTitle(target.getLogin());
        chat.setGroupChat(false);
        chat.setLastMessage("");
        ChatEntity saved = chatRepository.save(chat);

        ChatMemberEntity creator = new ChatMemberEntity(saved.getId(), userId);
        chatMemberRepository.save(creator);
        chatMemberRepository.save(new ChatMemberEntity(saved.getId(), target.getId()));
        publishChatsForChat(saved.getId());

        return toView(saved, userId, creator);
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
        List<Long> memberIds = memberIds(chatId);
        messageRepository.deleteByChatId(chatId);
        chatMemberRepository.deleteByChatId(chatId);
        chatRepository.delete(chat);
        publishChatsForUsers(memberIds);
    }

    @Transactional
    public void markChatRead(Long chatId, Long userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        if (!chatRepository.existsById(chatId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Чат не найден");
        }
        if (!chatMemberRepository.existsByChatIdAndUserId(chatId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к чату");
        }
        messageRepository.markRead(chatId, userId);
        List<Long> ids = memberIds(chatId);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("chatId", chatId);
        realtimeService.sendEventToUsers(ids, "messages.read", fields);
        publishChatsForUsers(ids);
    }

    public void recordTyping(Long chatId, Long userId, boolean typing) {
        if (chatId == null || userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        if (!chatRepository.existsById(chatId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Чат не найден");
        }
        if (!chatMemberRepository.existsByChatIdAndUserId(chatId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к чату");
        }
        typingService.updateTyping(chatId, userId, typing);
        List<Long> recipients = memberIds(chatId).stream()
                .filter(id -> !id.equals(userId))
                .toList();
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("chatId", chatId);
        fields.put("userId", userId);
        fields.put("typing", typing);
        realtimeService.sendEventToUsers(recipients, "typing", fields);
    }

    public void publishMessageEvent(String type, MessageEntity message) {
        List<Long> ids = memberIds(message.getChatId());
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("chatId", message.getChatId());
        fields.put("message", realtimeService.messagePayload(message));
        realtimeService.sendEventToUsers(ids, type, fields);
        publishChatsForUsers(ids);
    }

    public void publishMessageDeleted(long chatId, long messageId) {
        List<Long> ids = memberIds(chatId);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("chatId", chatId);
        fields.put("messageId", messageId);
        realtimeService.sendEventToUsers(ids, "message.deleted", fields);
        publishChatsForUsers(ids);
    }

    public void publishChatsForChat(long chatId) {
        publishChatsForUsers(memberIds(chatId));
    }

    public void publishChatsForUserChats(Long userId) {
        Set<Long> ids = new LinkedHashSet<>();
        ids.add(userId);
        for (ChatEntity chat : chatRepository.findByMemberUserId(userId)) {
            ids.addAll(memberIds(chat.getId()));
        }
        publishChatsForUsers(ids);
    }

    public void publishChatsForUsers(Collection<Long> userIds) {
        for (Long userId : new LinkedHashSet<>(userIds)) {
            List<Map<String, Object>> payload = new ArrayList<>();
            for (ChatView view : getChatsForUser(userId)) {
                payload.add(realtimeService.chatPayload(view));
            }
            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("chats", payload);
            realtimeService.sendEventToUsers(List.of(userId), "chats.updated", fields);
        }
    }

    private List<Long> memberIds(Long chatId) {
        return chatMemberRepository.findByChatId(chatId).stream()
                .map(ChatMemberEntity::getUserId)
                .toList();
    }

    private ChatView toView(ChatEntity chat, Long viewerId, ChatMemberEntity member) {
        boolean pinned = member != null && member.isPinned();
        boolean typing = false;
        for (ChatMemberEntity chatMember : chatMemberRepository.findByChatId(chat.getId())) {
            if (!chatMember.getUserId().equals(viewerId)
                    && typingService.isTyping(chat.getId(), chatMember.getUserId())) {
                typing = true;
                break;
            }
        }
        return new ChatView(
                chat.getId(),
                resolveTitle(chat, viewerId),
                chat.isGroupChat(),
                chat.getLastMessage(),
                messageRepository.countUnread(chat.getId(), viewerId),
                resolveAvatarPath(chat, viewerId),
                pinned,
                chat.getLastMessageAt(),
                pinned && member != null ? member.getPinnedAt() : null,
                typing
        );
    }

    private String resolveAvatarPath(ChatEntity chat, Long viewerId) {
        if (chat.isGroupChat()) {
            return "";
        }
        for (ChatMemberEntity member : chatMemberRepository.findByChatId(chat.getId())) {
            if (member.getUserId().equals(viewerId)) {
                continue;
            }
            return profileRepository.findById(member.getUserId())
                    .map(ProfileEntity::getAvatarPath)
                    .orElse("");
        }
        return "";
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
