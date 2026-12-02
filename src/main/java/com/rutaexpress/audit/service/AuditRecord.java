package com.rutaexpress.audit.service;

import com.rutaexpress.contracts.ShipmentStatus;
import java.time.Instant;
import java.util.UUID;

/** Hecho auditable, independiente del tópico del que llegó. */
public record AuditRecord(UUID eventId, String eventType, Long shipmentId, String trackingNumber,
        ShipmentStatus status, ShipmentStatus previousStatus, String actor, String source, Instant occurredAt) {
}
