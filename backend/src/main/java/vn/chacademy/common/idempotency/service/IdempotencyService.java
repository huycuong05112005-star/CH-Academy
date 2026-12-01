package vn.chacademy.common.idempotency.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.chacademy.common.idempotency.entity.IdempotencyRecord;
import vn.chacademy.common.idempotency.repository.IdempotencyRecordRepository;

import java.util.Optional;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
@Slf4j
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;
    private final ObjectMapper objectMapper;

    /**
     * Executes {@code action} at most once per (scope, idempotencyKey).
     * When {@code idempotencyKey} is blank, executes {@code action} directly.
     */
    @Transactional
    public <T> T execute(String scope, String idempotencyKey, Class<T> responseType, Supplier<T> action) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return action.get();
        }
        String normalizedKey = idempotencyKey.trim();
        Optional<IdempotencyRecord> existing = repository.findByIdempotencyKeyAndScope(normalizedKey, scope);
        if (existing.isPresent()) {
            log.info("Phát hiện request trùng lặp [scope={}, key={}], trả về kết quả đã lưu", scope, normalizedKey);
            try {
                return objectMapper.readValue(existing.get().getResponsePayload(), responseType);
            } catch (JsonProcessingException ex) {
                throw new IllegalStateException("Không thể giải mã kết quả idempotency", ex);
            }
        }

        T result = action.get();
        try {
            String serialized = objectMapper.writeValueAsString(result);
            repository.save(IdempotencyRecord.builder()
                    .idempotencyKey(normalizedKey)
                    .scope(scope)
                    .responsePayload(serialized)
                    .build());
        } catch (JsonProcessingException ex) {
            log.warn("Không thể lưu idempotency key [scope={}, key={}]: {}", scope, normalizedKey, ex.getMessage());
        }
        return result;
    }
}
