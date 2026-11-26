package com.parking_service.parking_service.staff;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StaffRepository extends JpaRepository<Staff, Integer> {

    List<Staff> findAllByOrderByStaffIdAsc();

    Optional<Staff> findFirstByEmailIgnoreCaseAndStatusIgnoreCase(String email, String status);

    List<Staff> findAllByEmailIgnoreCaseAndStatusIgnoreCase(String email, String status);

    Optional<Staff> findFirstByNameIgnoreCaseAndEmailIgnoreCaseAndStatusIgnoreCase(
            String name, String email, String status);

    @Query("SELECT s FROM Staff s WHERE LOWER(s.name) = LOWER(:input) "
            + "OR LOWER(s.email) = LOWER(:input) OR s.phone = :input")
    List<Staff> findLoginCandidates(@Param("input") String input);

    List<Staff> findByPhone(String phone);

    long countByNameIgnoreCaseOrEmailIgnoreCase(String name, String email);

    @Query("SELECT COUNT(s) FROM Staff s "
            + "WHERE (LOWER(s.name) = LOWER(:name) OR LOWER(s.email) = LOWER(:email)) "
            + "AND s.staffId <> :excludeId")
    long countByNameOrEmailExcluding(
            @Param("name") String name,
            @Param("email") String email,
            @Param("excludeId") Integer excludeId);

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndStaffIdNot(String phone, Integer excludeId);

    boolean existsByEmailIgnoreCaseAndStaffIdNot(String email, Integer excludeId);
}
