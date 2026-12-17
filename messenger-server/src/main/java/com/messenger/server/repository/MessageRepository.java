package com.messenger.server.repository;

import com.messenger.server.entity.MessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MessageRepository extends JpaRepository<MessageEntity, Long> {
    List<MessageEntity> findByChatIdOrderBySentAtAsc(Long chatId);

    @Modifying
    @Query("delete from MessageEntity m where m.chatId = :chatId")
    int deleteByChatId(@Param("chatId") Long chatId);
}
