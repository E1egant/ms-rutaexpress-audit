package com.rutaexpress.audit.messaging;

import com.rutaexpress.audit.service.AuditRecord;
import com.rutaexpress.audit.service.AuditService;
import com.rutaexpress.contracts.MessagingConstants;
import com.rutaexpress.contracts.event.ShipmentEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ShipmentEventConsumer {

    private final AuditService service;

    public ShipmentEventConsumer(AuditService service) {
        this.service = service;
    }

    @KafkaListener(id = "audit-shipments", topics = MessagingConstants.SHIPMENT_EVENTS_TOPIC, groupId = "audit",
            properties = "spring.json.value.default.type=com.rutaexpress.contracts.event.ShipmentEvent")
    public void onEvent(ShipmentEvent event) {
        EventValidator.validate(event.eventId(), event.shipmentId(), event.status(), event.occurredAt());
        service.record(new AuditRecord(event.eventId(), event.eventType(), event.shipmentId(),
                event.trackingNumber(), event.status(), event.previousStatus(), event.actor(), null,
                event.occurredAt()));
    }
}
