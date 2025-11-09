package com.queuectl.db;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.TypedQuery;
import java.util.List;

public class ConfigRepository {
    private final EntityManager em;

    public ConfigRepository(EntityManager em) {
        this.em = em;
    }

    public void save(String key, String value) {
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            ConfigEntity existing = em.find(ConfigEntity.class, key);
            if (existing != null) {
                existing.setValue(value);
                em.merge(existing);
            } else {
                em.persist(new ConfigEntity(key, value));
            }
            tx.commit();
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        }
    }

    public String get(String key) {
        ConfigEntity cfg = em.find(ConfigEntity.class, key);
        return cfg != null ? cfg.getValue() : null;
    }

    public List<ConfigEntity> getAll() {
        TypedQuery<ConfigEntity> q = em.createQuery("SELECT c FROM ConfigEntity c", ConfigEntity.class);
        return q.getResultList();
    }
}
