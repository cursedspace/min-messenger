package com.messenger.server.service;

import com.messenger.server.entity.ProfileEntity;
import com.messenger.server.entity.UserEntity;
import com.messenger.server.repository.ProfileRepository;
import com.messenger.server.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final ChatService chatService;

    public ProfileService(UserRepository userRepository, ProfileRepository profileRepository, ChatService chatService) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.chatService = chatService;
    }

    public record ProfileView(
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
    public ProfileView getProfile(Long userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Пользователь не найден"));
        ProfileEntity profile = profileRepository.findById(userId).orElse(null);
        String name = profile == null || profile.getName() == null ? user.getLogin() : profile.getName();
        String phone = profile == null || profile.getPhone() == null ? "" : profile.getPhone();
        String description = profile == null ? "" : (profile.getDescription() == null ? "" : profile.getDescription());
        String avatarPath = profile == null || profile.getAvatarPath() == null ? "" : profile.getAvatarPath();
        boolean online = profile != null && profile.isOnline();
        OffsetDateTime lastActive = profile == null ? null : profile.getLastActive();
        boolean hideActivity = profile != null && profile.isHideActivity();
        return new ProfileView(user.getId(), user.getLogin(), name, phone, description, avatarPath,
                online, lastActive, hideActivity);
    }

    @Transactional
    public ProfileView updateProfile(
            Long userId,
            String rawName,
            String rawPhone,
            String rawDescription,
            String rawAvatarPath,
            boolean hideActivity
    ) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Пользователь не найден"));

        String name = rawName == null ? "" : rawName.trim();
        String phone = rawPhone == null ? "" : rawPhone.trim();
        String description = rawDescription == null ? "" : rawDescription.trim();
        String avatarPath = rawAvatarPath == null ? "" : rawAvatarPath.trim();

        if (name.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Имя не может быть пустым");
        }
        if (name.length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Имя не должно быть длиннее 20 символов");
        }
        if (phone.length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Телефон не должен быть длиннее 20 символов");
        }
        if (description.length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Описание не должно быть длиннее 150 символов");
        }
        if (avatarPath.length() > 300) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Путь к аватарке слишком длинный");
        }

        ProfileEntity profile = profileRepository.findById(userId).orElseGet(() -> {
            ProfileEntity created = new ProfileEntity();
            created.setUserId(userId);
            return created;
        });
        profile.setName(name);
        profile.setPhone(phone.isEmpty() ? null : phone);
        profile.setDescription(description.isEmpty() ? null : description);
        profile.setAvatarPath(avatarPath.isEmpty() ? null : avatarPath);
        profile.setHideActivity(hideActivity);
        profileRepository.save(profile);
        chatService.publishChatsForUserChats(userId);

        return new ProfileView(user.getId(), user.getLogin(), name, phone, description, avatarPath,
                profile.isOnline(), profile.getLastActive(), hideActivity);
    }
}
