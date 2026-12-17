package com.messenger.server.service;

import com.messenger.server.entity.ProfileEntity;
import com.messenger.server.entity.UserEntity;
import com.messenger.server.repository.ProfileRepository;
import com.messenger.server.repository.UserRepository;
import com.messenger.server.validation.NotBlank;
import com.messenger.server.validation.ReflectionValidator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;

    public AuthService(UserRepository userRepository, ProfileRepository profileRepository) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
    }

    public record AuthUser(Long id, String login, String name) {}

    private record RegisterFields(
            @NotBlank(message = "Логин не может быть пустым") String login,
            @NotBlank(message = "Пароль не может быть пустым") String password,
            @NotBlank(message = "Имя не может быть пустым") String name,
            String phone
    ) {}

    @Transactional
    public AuthUser register(String rawLogin, String password, String rawName, String rawPhone) {
        RegisterFields fields = new RegisterFields(
                rawLogin == null ? null : rawLogin.trim(),
                password,
                rawName == null ? null : rawName.trim(),
                rawPhone == null ? "" : rawPhone.trim()
        );
        try {
            ReflectionValidator.validate(fields);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }

        String login = fields.login();
        String name = fields.name();
        String phone = fields.phone();
        String pass = fields.password();

        if (login.length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Логин не должен быть длиннее 20 символов");
        }
        if (name.length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Имя не должно быть длиннее 20 символов");
        }
        if (phone.length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Телефон не должен быть длиннее 20 символов");
        }
        if (userRepository.existsByLogin(login)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Логин уже занят");
        }

        String salt = PasswordHasher.generateSalt();

        UserEntity user = new UserEntity();
        user.setLogin(login);
        user.setPasswordSalt(salt);
        user.setPasswordHash(PasswordHasher.hash(pass, salt));
        UserEntity savedUser = userRepository.save(user);

        ProfileEntity profile = new ProfileEntity();
        profile.setUserId(savedUser.getId());
        profile.setName(name);
        profile.setPhone(phone.isEmpty() ? null : phone);
        profile.setLastActive(OffsetDateTime.now());
        profileRepository.save(profile);

        return new AuthUser(savedUser.getId(), savedUser.getLogin(), profile.getName());
    }

    @Transactional(readOnly = true)
    public AuthUser login(String rawLogin, String password) {
        String login = rawLogin == null ? "" : rawLogin.trim();
        String pass = password == null ? "" : password;
        if (login.isEmpty() || pass.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Введите логин и пароль");
        }

        UserEntity user = userRepository.findByLogin(login)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неверный логин или пароль"));

        if (!PasswordHasher.matches(pass, user.getPasswordSalt(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неверный логин или пароль");
        }

        String name = profileRepository.findById(user.getId())
                .map(ProfileEntity::getName)
                .orElse(user.getLogin());
        return new AuthUser(user.getId(), user.getLogin(), name);
    }
}
