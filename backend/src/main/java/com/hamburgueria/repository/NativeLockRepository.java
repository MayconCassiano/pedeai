package com.hamburgueria.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import org.springframework.stereotype.Repository;

@Repository
public class NativeLockRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public boolean insertIdempotencyKey(Long storeId, String key) {
        @SuppressWarnings("unchecked")
        var rows = entityManager.createNativeQuery(
                        "INSERT INTO order_idempotency_keys (store_id, idempotency_key) "
                                + "VALUES (:storeId, :key) "
                                + "ON CONFLICT (store_id, idempotency_key) DO NOTHING "
                                + "RETURNING idempotency_key")
                .setParameter("storeId", storeId)
                .setParameter("key", key)
                .getResultList();
        return !rows.isEmpty();
    }

    public void ensureDailySequenceRow(Long storeId, LocalDate date) {
        entityManager.createNativeQuery(
                        "INSERT INTO order_daily_sequence (store_id, order_date, last_number) "
                                + "VALUES (:storeId, :d, 0) "
                                + "ON CONFLICT (store_id, order_date) DO NOTHING")
                .setParameter("storeId", storeId)
                .setParameter("d", date)
                .executeUpdate();
    }
}
