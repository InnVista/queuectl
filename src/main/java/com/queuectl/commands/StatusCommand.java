package com.queuectl.commands;

import com.queuectl.db.ConfigRepository;
import com.queuectl.db.JpaUtil;
import com.queuectl.worker.WorkerManager;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import picocli.CommandLine.Command;

@Command(
    name = "status",
    description = "Display system status: job states, workers, and configuration"
)
public class StatusCommand implements Runnable {

    @Override
    public void run() {
        EntityManager em = null;
        try {
            em = JpaUtil.getEntityManager();

            // Count jobs by state
            String[] states = {"PENDING", "PROCESSING", "COMPLETED", "DEAD"};
            System.out.println("\n=== QueueCtl System Status ===");

            System.out.println("📦 Job Summary:");
            for (String state : states) {
                TypedQuery<Long> query = em.createQuery(
                    "SELECT COUNT(j) FROM JobEntity j WHERE j.state = :state", Long.class);
                query.setParameter("state", state);
                Long count = query.getSingleResult();
                System.out.printf("  %-12s : %d%n", state, count);
            }

            // Show total jobs
            TypedQuery<Long> totalQuery = em.createQuery(
                "SELECT COUNT(j) FROM JobEntity j", Long.class);
            Long total = totalQuery.getSingleResult();
            System.out.printf("  %-12s : %d%n", "TOTAL", total);

            // Show active worker info (from static registry)
            int activeWorkers = WorkerManager.getActiveWorkerCount();
            System.out.println("\n🧩 Workers:");
            System.out.printf("  Active threads: %d%n", activeWorkers);

            // Load config values
            ConfigRepository cfgRepo = new ConfigRepository(em);
            String retries = cfgRepo.get("max-retries");
            String backoff = cfgRepo.get("backoff-base");

            System.out.println("\n⚙️ Configuration:");
            System.out.printf("  max-retries  : %s%n", retries != null ? retries : "3 (default)");
            System.out.printf("  backoff-base : %s%n", backoff != null ? backoff : "2 (default)");

            System.out.println("\n✅ System check complete.\n");

        } catch (Exception e) {
            System.err.println("❌ Failed to retrieve status: " + e.getMessage());
        } finally {
            if (em != null && em.isOpen()) em.close();
        }
    }
}
