package com.parking_service.parking_service.account;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AccountRepository extends JpaRepository<Account, Integer>, JpaSpecificationExecutor<Account> {

    Optional<Account> findFirstByEmailIgnoreCase(String email);

    List<Account> findAllByEmailIgnoreCase(String email);

    Optional<Account> findFirstByEmailIgnoreCaseAndStatusIgnoreCase(String email, String status);

    Optional<Account> findFirstByIdentityCard(String identityCard);

    boolean existsByEmailIgnoreCaseAndAccountIdNot(String email, Integer accountId);

    boolean existsByPhoneAndAccountIdNot(String phone, Integer accountId);

    boolean existsByPhone(String phone);

    List<Account> findAllByOrderByAccountIdAsc();
}
