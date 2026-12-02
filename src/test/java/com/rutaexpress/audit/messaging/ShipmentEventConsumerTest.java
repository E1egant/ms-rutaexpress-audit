package com.rutaexpress.audit.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.rutaexpress.audit.domain.AuditEntry;
import com.rutaexpress.audit.domain.AuditEntryRepository;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.ContainerTestUtils;
import org.springframework.kafka.test.utils.KafkaTestUtils;

/** Flujo real contra un broker embebido: consumo, idempotencia y DLT. */
@SpringBootTest(properties = {"spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "rutaexpress.kafka.replicas=1"})
@EmbeddedKafka(partitions = 3, topics = {"shipments.events", "audit.timeline",
        "shipments.events.audit.DLT", "audit.timeline.audit.DLT"})
class ShipmentEventConsumerTest {

    @Autowired
    EmbeddedKafkaBroker broker;

    @Autowired
    AuditEntryRepository repository;

    @Autowired
    KafkaListenerEndpointRegistry registry;

    @Test
    void consumeAmbosTopicosSinDuplicarYMandaLoInvalidoALaDlt() throws Exception {
        registry.getListenerContainers().forEach(c -> ContainerTestUtils.waitForAssignment(c, 3));
        UUID eventId = UUID.randomUUID();
        String base = "\"eventId\":\"" + eventId + "\",\"eventType\":\"SHIPMENT_CREATED\",\"shipmentId\":5,"
                + "\"status\":\"CREATED\",\"actor\":\"ana\",\"occurredAt\":\"2026-09-21T12:00:00Z\"";
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(broker), new StringSerializer(), new StringSerializer()));

        producer.send("shipments.events", "5", "{" + base + "}").get();
        producer.send("audit.timeline", eventId.toString(), "{" + base + ",\"source\":\"shipments\"}").get();
        producer.send("shipments.events", "5", "esto no es json").get();
        producer.send("shipments.events", "5", "{\"shipmentId\":5}").get();

        Map<String, Object> props = KafkaTestUtils.consumerProps("dlt-check", "false", broker);
        props.put("auto.offset.reset", "earliest");
        try (var consumer = new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(),
                new StringDeserializer()).createConsumer()) {
            consumer.subscribe(List.of("shipments.events.audit.DLT"));
            var dead = KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(30), 2);
            assertThat(dead).extracting(ConsumerRecord::value)
                    .anyMatch("esto no es json"::equals)
                    .anyMatch(v -> v.contains("\"shipmentId\":5"));
        }

        await(() -> repository.findByEventId(eventId).map(AuditEntry::getSource).isPresent());
        assertThat(repository.findAll()).hasSize(1);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 20_000;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < deadline) {
            Thread.sleep(200);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }
}
