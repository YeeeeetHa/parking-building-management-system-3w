package com.parking_service.parking_service.notification;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SystemNotificationRepository extends JpaRepository<SystemNotification, Integer> {

    @Query("SELECT s FROM SystemNotification s WHERE s.targetRole = 'ALL' "
            + "OR (s.targetRole = 'USER' AND s.customer.customerId = :customerId) "
            + "ORDER BY s.createdAt DESC")
    List<SystemNotification> findForCustomer(@Param("customerId") Integer customerId, Pageable pageable);

    @Query("SELECT s FROM SystemNotification s WHERE s.targetRole = 'ALL' ORDER BY s.createdAt DESC")
    List<SystemNotification> findBroadcastAll(Pageable pageable);

    @Query("SELECT s FROM SystemNotification s WHERE s.targetRole IN ('ALL', 'ADMIN') ORDER BY s.createdAt DESC")
    List<SystemNotification> findForAdmin(Pageable pageable);

    @Query("SELECT s FROM SystemNotification s WHERE s.targetRole IN ('ALL', 'STAFF', 'MANAGER') "
            + "ORDER BY s.createdAt DESC")
    List<SystemNotification> findForStaff(Pageable pageable);
}
