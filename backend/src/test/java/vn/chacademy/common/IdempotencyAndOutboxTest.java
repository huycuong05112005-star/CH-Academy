package vn.chacademy.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import vn.chacademy.common.idempotency.service.IdempotencyService;
import vn.chacademy.common.outbox.repository.OutboxEventRepository;
import vn.chacademy.common.outbox.service.OutboxRelayWorker;
import vn.chacademy.common.outbox.service.OutboxService;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
class IdempotencyAndOutboxTest {

    @Autowired
    private IdempotencyService idempotencyService;

    @Autowired
    private OutboxService outboxService;

    @Autowired
    private OutboxRelayWorker outboxRelayWorker;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Test
    void idempotencyServiceExecutesActionAtMostOncePerKey() {
        AtomicInteger counter = new AtomicInteger(0);
        String key = "test-idem-key-001";

        String first = idempotencyService.execute("TEST_SCOPE", key, String.class, () -> {
            counter.incrementAndGet();
            return "PAY-100";
        });
        String second = idempotencyService.execute("TEST_SCOPE", key, String.class, () -> {
            counter.incrementAndGet();
            return "PAY-200";
        });

        assertEquals("PAY-100", first);
        assertEquals("PAY-100", second);
        assertEquals(1, counter.get());
    }

    @Test
    void outboxServiceEnqueuesAndRelayProcessesEvent() {
        outboxService.enqueue("PAYMENT", "999", "PAYMENT_RECORDED", Map.of("amount", 500000));
        outboxRelayWorker.processPendingEvents();

        var processed = outboxEventRepository.findAll().stream()
                .filter(e -> "999".equals(e.getAggregateId()) && "PAYMENT_RECORDED".equals(e.getEventType()))
                .findFirst()
                .orElseThrow();
        assertEquals("PROCESSED", processed.getStatus());
    }
}
