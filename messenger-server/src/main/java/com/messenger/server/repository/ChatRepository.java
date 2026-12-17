package com.messenger.server.repository;

import com.messenger.server.entity.ChatEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatRepository extends JpaRepository<ChatEntity, Long> {
    List<ChatEntity> findAllByOrderByIdAsc();

    @Query("""
            select c from ChatEntity c
            where c.id in (select m.chatId from ChatMemberEntity m where m.userId = :userId)
            order by c.id asc
            """)
    List<ChatEntity> findByMemberUserId(@Param("userId") Long userId);

    @Query("""
            select c from ChatEntity c
            where c.groupChat = false
              and c.id in (select m1.chatId from ChatMemberEntity m1 where m1.userId = :firstUserId)
              and c.id in (select m2.chatId from ChatMemberEntity m2 where m2.userId = :secondUserId)
            order by c.id asc
            """)
    List<ChatEntity> findPersonalBetween(
            @Param("firstUserId") Long firstUserId,
            @Param("secondUserId") Long secondUserId
    );
}
