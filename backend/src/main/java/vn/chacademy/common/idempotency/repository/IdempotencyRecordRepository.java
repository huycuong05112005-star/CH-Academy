package vn.chacademy.common.idempotency.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.chacademy.common.idempotency.entity.IdempotencyRecord;

import java.util.Optional;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {
    Optional<IdempotencyRecord> findByIdempotencyKeyAndScope(String idempotencyKey, String scope);
}
