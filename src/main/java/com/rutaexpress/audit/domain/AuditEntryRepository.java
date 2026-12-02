package com.rutaexpress.audit.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditEntryRepository
        extends JpaRepository<AuditEntry, Long>, JpaSpecificationExecutor<AuditEntry> {

    Optional<AuditEntry> findByEventId(UUID eventId);

    List<AuditEntry> findByShipmentIdOrderByOccurredAtAsc(Long shipmentId);
}
