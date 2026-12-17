package com.messenger.server.repository;

import com.messenger.server.entity.ChatMemberEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMemberRepository extends JpaRepository<ChatMemberEntity, ChatMemberEntity.Key> {
    List<ChatMemberEntity> findByChatId(Long chatId);
    boolean existsByChatIdAndUserId(Long chatId, Long userId);
    void deleteByChatId(Long chatId);
}
