package com.parking_service.parking_service.notification;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SystemNotificationRepository extends JpaRepository<SystemNotification, Integer> {

    @Query("SELECT s FROM SystemNotification s WHERE s.targetRole IN ('ALL', :accountType) "
            + "OR (s.targetRole = 'USER' AND s.account.accountId = :accountId) "
            + "ORDER BY s.createdAt DESC, s.notificationId DESC")
    List<SystemNotification> findForAccount(
            @Param("accountId") Integer accountId,
            @Param("accountType") String accountType,
            Pageable pageable);

    @Query("SELECT s FROM SystemNotification s WHERE s.targetRole = 'ALL' ORDER BY s.createdAt DESC")
    List<SystemNotification> findBroadcastAll(Pageable pageable);
}
