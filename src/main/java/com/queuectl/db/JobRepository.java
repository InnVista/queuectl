package com.queuectl.db;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class JobRepository {
	private final EntityManager em;

	public JobRepository(EntityManager em) {
		this.em = em;
	}

	public void save(JobEntity job) {
		EntityTransaction tx = em.getTransaction();
		tx.begin();
		if (job.getId() == null)
			em.persist(job);
		else
			em.merge(job);
		tx.commit();
	}

	public List<JobEntity> findAll() {
		TypedQuery<JobEntity> query = em.createQuery("SELECT j FROM JobEntity j ORDER BY j.createdAt DESC",
				JobEntity.class);
		return query.getResultList();
	}

	public JobEntity fetchAndLockNextPendingJob() {
		// Begin a transaction — caller must handle EntityManager lifecycle if needed.
		EntityTransaction tx = em.getTransaction();
		try {
			tx.begin();
			TypedQuery<JobEntity> q = em.createQuery(
					"SELECT j FROM JobEntity j WHERE j.state = :pending AND j.nextAttemptAt <= :now ORDER BY j.createdAt ASC",
					JobEntity.class);
			q.setParameter("pending", "PENDING");
			q.setParameter("now", Instant.now());
			q.setMaxResults(1);
			q.setLockMode(LockModeType.PESSIMISTIC_WRITE); // lock the row

			List<JobEntity> list = q.getResultList();
			if (list.isEmpty()) {
				tx.commit();
				return null;
			}
			JobEntity job = list.get(0);
			// mark processing and update timestamp
			job.setState("PROCESSING");
			job.setUpdatedAt(Instant.now());
			em.merge(job);
			tx.commit();
			return job;
		} catch (Exception ex) {
			if (tx.isActive())
				tx.rollback();
			throw ex;
		}
	}

	public JobEntity findById(Long id) {
		return em.find(JobEntity.class, id);
	}

	public JobEntity findByName(String name) {
		try {
			TypedQuery<JobEntity> q = em.createQuery("SELECT j FROM JobEntity j WHERE j.name = :name", JobEntity.class);
			q.setParameter("name", name);
			return q.getSingleResult();
		} catch (NoResultException e) {
			return null;
		}
	}

	public List<JobEntity> findByState(String upperCase) {
		try {
			TypedQuery<JobEntity> q = em.createQuery("SELECT j FROM JobEntity j WHERE j.state = :state",
					JobEntity.class);
			q.setParameter("state", upperCase);
			return q.getResultList();
		} catch (NoResultException e) {
			return null;
		}
	}

	public JobEntity fetchAndLockNextJob() {
		EntityTransaction tx = em.getTransaction();
		try {
			tx.begin();

			TypedQuery<JobEntity> q = em.createQuery(
					"SELECT j FROM JobEntity j " + "WHERE (j.state = 'PENDING' OR j.state = 'FAILED') "
							+ "AND j.nextAttemptAt <= CURRENT_TIMESTAMP " + "ORDER BY j.createdAt ASC",
					JobEntity.class);
			q.setMaxResults(1);
			q.setLockMode(LockModeType.PESSIMISTIC_WRITE);

			List<JobEntity> list = q.getResultList();
			if (list.isEmpty()) {
				tx.commit();
				return null;
			}

			JobEntity job = list.get(0);

			// 2️⃣ Double-check that it's still available
			if (!"PENDING".equals(job.getState()) && !"FAILED".equals(job.getState())) {
				tx.commit();
				return null;
			}

			// 3️⃣ Mark as processing (atomic claim)
			job.setState("PROCESSING");
			job.setUpdatedAt(Instant.now());
			em.merge(job);

			// 4️⃣ Commit claim — this releases lock
			tx.commit();

			System.out.printf("🔒 [DB-Lock] Claimed job %d for processing%n", job.getId());
			return job;

		} catch (Exception ex) {
			if (tx.isActive())
				tx.rollback();
			throw ex;
		}
	}

	/** Mark job as completed */
	public void markCompleted(JobEntity job) {
		updateState(job, "COMPLETED");
	}

	public JobUpdateResult markFailed(JobEntity job, int backoffBase, int maxRetries) {
		EntityTransaction tx = em.getTransaction();
		try {
			tx.begin();
			JobEntity managed = em.find(JobEntity.class, job.getId(), LockModeType.PESSIMISTIC_WRITE);
			managed.setAttempts(managed.getAttempts() + 1);
			managed.setUpdatedAt(Instant.now());

			if (managed.getAttempts() >= maxRetries) {
				managed.setState("DEAD");
				em.merge(managed);
				tx.commit();
				return new JobUpdateResult("DEAD", managed.getAttempts(), null);
			} else {
				managed.setState("FAILED");
				int delay = (int) Math.pow(backoffBase, managed.getAttempts());
				// add safety + jitter
				int jitter = ThreadLocalRandom.current().nextInt(0, 3); // 0..2s random
				managed.setNextAttemptAt(Instant.now().plusSeconds(delay + 5 + jitter));
				em.merge(managed);
				tx.commit();
				return new JobUpdateResult("FAILED", managed.getAttempts(), managed.getNextAttemptAt());
			}
		} catch (Exception ex) {
			if (tx.isActive())
				tx.rollback();
			throw ex;
		}
	}

	private void updateState(JobEntity job, String state) {
		EntityTransaction tx = em.getTransaction();
		tx.begin();
		JobEntity managed = em.find(JobEntity.class, job.getId());
		managed.setState(state);
		managed.setUpdatedAt(Instant.now());
		em.merge(managed);
		tx.commit();
	}
}
