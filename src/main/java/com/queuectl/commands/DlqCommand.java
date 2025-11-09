package com.queuectl.commands;

import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;
import com.queuectl.db.*;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.util.List;

@Command(
    name = "dlq",
    description = "Manage Dead Letter Queue (DLQ)",
    subcommands = { DlqCommand.ListDlq.class, DlqCommand.RetryDlq.class }
)
public class DlqCommand {

    @Command(name = "list", description = "List all jobs in the Dead Letter Queue")
    static class ListDlq implements Runnable {
        @Override
        public void run() {
            EntityManager em = null;
            try {
                em = JpaUtil.getEntityManager();
                TypedQuery<JobEntity> query = em.createQuery(
                    "SELECT j FROM JobEntity j WHERE j.state = :state ORDER BY j.updatedAt DESC",
                    JobEntity.class);
                query.setParameter("state", "DEAD");
                List<JobEntity> jobs = query.getResultList();

                if (jobs.isEmpty()) {
                    System.out.println("🟢 DLQ is empty — no permanently failed jobs.");
                    return;
                }

                System.out.printf("%-5s %-20s %-25s %-10s %-8s %-10s %-25s%n",
                        "ID", "NAME", "COMMAND", "STATE", "ATTEMPTS", "MAX_RT", "UPDATED_AT");
                System.out.println("--------------------------------------------------------------------------------------------");
                jobs.forEach(job -> System.out.printf("%-5d %-20s %-25s %-10s %-8d %-10d %-25s%n",
                        job.getId(), job.getName(), job.getCommand(),
                        job.getState(), job.getAttempts(), job.getMaxRetries(), job.getUpdatedAt()));

            } catch (Exception e) {
                System.err.println("❌ Error listing DLQ jobs: " + e.getMessage());
            } finally {
                if (em != null && em.isOpen()) em.close();
            }
        }
    }

    @Command(name = "retry", description = "Retry a job from DLQ by ID")
    static class RetryDlq implements Runnable {

        @Parameters(index = "0", description = "Job ID to retry")
        private String jobId;

        @Override
        public void run() {
            EntityManager em = null;
            try {
                em = JpaUtil.getEntityManager();
                JobRepository repo = new JobRepository(em);
                JobEntity job = repo.findByName(jobId);

                if (job == null) {
                    System.err.printf("❌ No job found with ID %d.%n", jobId);
                    return;
                }

                if (!"DEAD".equals(job.getState())) {
                    System.err.printf("⚠️ Job %d is not in DLQ (current state: %s).%n", jobId, job.getState());
                    return;
                }

                // Reset state for retry
                job.setState("FAILED");
                job.setAttempts(0);
                job.setNextAttemptAt(java.time.Instant.EPOCH);
                job.setUpdatedAt(java.time.Instant.now());

                repo.save(job);
                System.out.printf("🔁 Job %d moved from DLQ to PENDING for retry.%n", jobId);

            } catch (Exception e) {
                System.err.println("❌ Error retrying DLQ job: " + e.getMessage());
            } finally {
                if (em != null && em.isOpen()) em.close();
            }
        }
    }
}
