package com.messenger.server.service;

import com.messenger.server.entity.ProfileEntity;
import com.messenger.server.entity.UserEntity;
import com.messenger.server.repository.ProfileRepository;
import com.messenger.server.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;

    public ProfileService(UserRepository userRepository, ProfileRepository profileRepository) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
    }

    public record ProfileView(Long userId, String login, String name, String description) {}

    @Transactional(readOnly = true)
    public ProfileView getProfile(Long userId) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Пользователь не найден"));
        ProfileEntity profile = profileRepository.findById(userId).orElse(null);
        String name = profile == null || profile.getName() == null ? user.getLogin() : profile.getName();
        String description = profile == null ? "" : (profile.getDescription() == null ? "" : profile.getDescription());
        return new ProfileView(user.getId(), user.getLogin(), name, description);
    }

    @Transactional
    public ProfileView updateProfile(Long userId, String rawName, String rawDescription) {
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Не указан пользователь");
        }
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Пользователь не найден"));

        String name = rawName == null ? "" : rawName.trim();
        String description = rawDescription == null ? "" : rawDescription.trim();
        if (name.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Имя не может быть пустым");
        }
        if (name.length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Имя не должно быть длиннее 20 символов");
        }
        if (description.length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Описание не должно быть длиннее 150 символов");
        }

        ProfileEntity profile = profileRepository.findById(userId).orElseGet(() -> {
            ProfileEntity created = new ProfileEntity();
            created.setUserId(userId);
            return created;
        });
        profile.setName(name);
        profile.setDescription(description.isEmpty() ? null : description);
        profileRepository.save(profile);

        return new ProfileView(user.getId(), user.getLogin(), name, description);
    }
}
