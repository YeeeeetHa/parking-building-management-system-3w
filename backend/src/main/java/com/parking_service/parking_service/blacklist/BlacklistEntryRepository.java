package com.parking_service.parking_service.blacklist;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BlacklistEntryRepository extends JpaRepository<BlacklistEntry, Integer> {
}
