package vn.chacademy.common.outbox.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.chacademy.common.outbox.entity.OutboxEvent;
import vn.chacademy.common.outbox.repository.OutboxEventRepository;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxRelayWorker {

    private static final int MAX_RETRIES = 5;
    private final OutboxEventRepository outboxEventRepository;

    @Scheduled(fixedDelayString = "${app.outbox.poll-ms:15000}")
    @Transactional
    public void processPendingEvents() {
        List<OutboxEvent> batch = outboxEventRepository
                .findByStatusAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
                        "PENDING", Instant.now(), PageRequest.of(0, 50));

        for (OutboxEvent event : batch) {
            try {
                log.debug("Xử lý outbox event [id={}, type={}, aggregate={}:{}]",
                        event.getId(), event.getEventType(), event.getAggregateType(), event.getAggregateId());
                event.setStatus("PROCESSED");
                event.setProcessedAt(Instant.now());
            } catch (Exception ex) {
                int nextRetry = event.getRetryCount() + 1;
                event.setRetryCount(nextRetry);
                event.setLastError(ex.getMessage());
                if (nextRetry >= MAX_RETRIES) {
                    event.setStatus("FAILED");
                } else {
                    event.setNextAttemptAt(Instant.now().plusSeconds(30L * nextRetry));
                }
                log.error("Lỗi xử lý outbox event [id={}]: {}", event.getId(), ex.getMessage());
            }
        }
        if (!batch.isEmpty()) {
            outboxEventRepository.saveAll(batch);
        }
    }
}
