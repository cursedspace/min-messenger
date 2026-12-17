package com.messenger.server.repository;

import com.messenger.server.entity.MessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MessageRepository extends JpaRepository<MessageEntity, Long> {
    List<MessageEntity> findByChatIdOrderBySentAtAscIdAsc(Long chatId);

    @Modifying
    @Query("delete from MessageEntity m where m.chatId = :chatId")
    int deleteByChatId(@Param("chatId") Long chatId);

    @Query("""
            select count(m) from MessageEntity m
            where m.chatId = :chatId and m.senderId <> :userId and m.read = false
            """)
    long countUnread(@Param("chatId") Long chatId, @Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update MessageEntity m set m.read = true
            where m.chatId = :chatId and m.senderId <> :userId and m.read = false
            """)
    int markRead(@Param("chatId") Long chatId, @Param("userId") Long userId);
}
