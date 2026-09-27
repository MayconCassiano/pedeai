package com.hamburgueria.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import org.springframework.stereotype.Repository;

@Repository
public class NativeLockRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public boolean insertIdempotencyKey(String key) {
        @SuppressWarnings("unchecked")
        var rows = entityManager.createNativeQuery(
                        "INSERT INTO order_idempotency_keys (idempotency_key) VALUES (:key) "
                                + "ON CONFLICT (idempotency_key) DO NOTHING RETURNING idempotency_key")
                .setParameter("key", key)
                .getResultList();
        return !rows.isEmpty();
    }

    public void ensureDailySequenceRow(LocalDate date) {
        entityManager.createNativeQuery(
                        "INSERT INTO order_daily_sequence (order_date, last_number) VALUES (:d, 0) "
                                + "ON CONFLICT (order_date) DO NOTHING")
                .setParameter("d", date)
                .executeUpdate();
    }
}
