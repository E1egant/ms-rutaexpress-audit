package com.rutaexpress.audit.messaging;

import com.rutaexpress.audit.service.AuditRecord;
import com.rutaexpress.audit.service.AuditService;
import com.rutaexpress.contracts.MessagingConstants;
import com.rutaexpress.contracts.event.AuditEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class AuditTimelineConsumer {

    private final AuditService service;

    public AuditTimelineConsumer(AuditService service) {
        this.service = service;
    }

    @KafkaListener(id = "audit-timeline", topics = MessagingConstants.AUDIT_TIMELINE_TOPIC, groupId = "audit-timeline",
            properties = "spring.json.value.default.type=com.rutaexpress.contracts.event.AuditEvent")
    public void onEvent(AuditEvent event) {
        EventValidator.validate(event.eventId(), event.shipmentId(), event.status(), event.occurredAt());
        service.record(new AuditRecord(event.eventId(), event.eventType(), event.shipmentId(),
                event.trackingNumber(), event.status(), event.previousStatus(), event.actor(), event.source(),
                event.occurredAt()));
    }
}
