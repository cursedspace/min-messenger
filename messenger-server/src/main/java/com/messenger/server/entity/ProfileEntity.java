package com.messenger.server.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "profiles")
public class ProfileEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, length = 20)
    private String name;

    @Column(length = 20)
    private String phone;

    @Column(length = 150)
    private String description;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Column(name = "avatar_path", length = 300)
    private String avatarPath;

    @Column(name = "last_active")
    private OffsetDateTime lastActive;

    @Column(name = "is_online", nullable = false)
    private boolean online = false;

    @Column(name = "hide_activity", nullable = false)
    private boolean hideActivity = false;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public String getAvatarPath() { return avatarPath; }
    public void setAvatarPath(String avatarPath) { this.avatarPath = avatarPath; }
    public OffsetDateTime getLastActive() { return lastActive; }
    public void setLastActive(OffsetDateTime lastActive) { this.lastActive = lastActive; }
    public boolean isOnline() { return online; }
    public void setOnline(boolean online) { this.online = online; }
    public boolean isHideActivity() { return hideActivity; }
    public void setHideActivity(boolean hideActivity) { this.hideActivity = hideActivity; }
}
