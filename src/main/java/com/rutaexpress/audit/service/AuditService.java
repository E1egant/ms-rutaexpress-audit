package com.rutaexpress.audit.service;

import com.rutaexpress.audit.domain.AuditEntry;
import com.rutaexpress.audit.domain.AuditEntryRepository;
import com.rutaexpress.audit.domain.AuditSpecifications;
import com.rutaexpress.contracts.ShipmentStatus;
import com.rutaexpress.contracts.dto.AuditEntryDto;
import java.time.Instant;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditEntryRepository repository;

    public AuditService(AuditEntryRepository repository) {
        this.repository = repository;
    }

    /**
     * Idempotente por eventId: el mismo cambio llega por los dos tópicos y puede reentregarse.
     * Sin transacción envolvente para poder releer si el otro listener insertó primero.
     */
    public void record(AuditRecord record) {
        try {
            upsert(record);
        } catch (DataIntegrityViolationException concurrentInsert) {
            upsert(record);
        }
    }

    private void upsert(AuditRecord record) {
        AuditEntry entry = repository.findByEventId(record.eventId()).orElseGet(AuditEntry::new);
        entry.setEventId(record.eventId());
        entry.setEventType(record.eventType());
        entry.setShipmentId(record.shipmentId());
        entry.setTrackingNumber(record.trackingNumber());
        entry.setStatus(record.status());
        entry.setPreviousStatus(record.previousStatus());
        entry.setActor(record.actor());
        if (record.source() != null) {
            entry.setSource(record.source());
        }
        entry.setOccurredAt(record.occurredAt());
        repository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<AuditEntryDto> list() {
        return repository.findAll().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<AuditEntryDto> listByShipment(Long shipmentId) {
        return repository.findByShipmentIdOrderByOccurredAtAsc(shipmentId).stream()
                .map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<AuditEntryDto> search(Long shipmentId, ShipmentStatus status, String actor,
            Instant from, Instant to) {
        return repository
                .findAll(AuditSpecifications.filter(shipmentId, status, actor, from, to),
                        Sort.by("occurredAt").ascending())
                .stream().map(this::toDto).toList();
    }

    private AuditEntryDto toDto(AuditEntry entry) {
        return new AuditEntryDto(entry.getId(), entry.getShipmentId(), entry.getTrackingNumber(),
                entry.getEventType(), entry.getStatus(), entry.getPreviousStatus(), entry.getActor(),
                entry.getSource(), entry.getOccurredAt());
    }
}
