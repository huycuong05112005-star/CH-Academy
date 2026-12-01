package vn.chacademy.common.outbox.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.chacademy.common.outbox.entity.OutboxEvent;
import vn.chacademy.common.outbox.repository.OutboxEventRepository;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    /**
     * Persists a domain event into the transactional outbox table within the caller's transaction.
     */
    @Transactional
    public void enqueue(String aggregateType, String aggregateId, String eventType, Object payloadObj) {
        try {
            String json = objectMapper.writeValueAsString(payloadObj);
            outboxEventRepository.save(OutboxEvent.builder()
                    .aggregateType(aggregateType)
                    .aggregateId(aggregateId)
                    .eventType(eventType)
                    .payload(json)
                    .status("PENDING")
                    .nextAttemptAt(Instant.now())
                    .build());
        } catch (JsonProcessingException ex) {
            log.warn("Không thể serialize outbox event [type={}, id={}]: {}", eventType, aggregateId, ex.getMessage());
        }
    }
}
