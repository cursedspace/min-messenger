package com.messenger.server.repository;

import com.messenger.server.entity.ProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {

    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("""
            update ProfileEntity p
            set p.online = false, p.lastActive = CURRENT_TIMESTAMP
            where p.online = true
            """)
    int resetAllOnline();
}
