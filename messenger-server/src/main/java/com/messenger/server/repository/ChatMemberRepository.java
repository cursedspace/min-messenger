package com.messenger.server.repository;

import com.messenger.server.entity.ChatMemberEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatMemberRepository extends JpaRepository<ChatMemberEntity, ChatMemberEntity.Key> {
    List<ChatMemberEntity> findByChatId(Long chatId);
    Optional<ChatMemberEntity> findByChatIdAndUserId(Long chatId, Long userId);
    boolean existsByChatIdAndUserId(Long chatId, Long userId);
    void deleteByChatId(Long chatId);
    long countByUserIdAndPinnedTrue(Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ChatMemberEntity m set m.hidden = false where m.chatId = :chatId")
    int unhideAll(@Param("chatId") Long chatId);
}
