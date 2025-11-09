package com.queuectl.worker;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import com.queuectl.db.ConfigRepository;
import com.queuectl.db.JobEntity;
import com.queuectl.db.JobRepository;
import com.queuectl.db.JobUpdateResult;
import com.queuectl.db.JpaUtil;

import jakarta.persistence.EntityManager;

public class WorkerManager {

    private final int workerCount;
    private final int backoffBase;
    private final int maxRetries;
    private final List<Thread> workers = new ArrayList<>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private static volatile int activeWorkers = 0;

    public static int getActiveWorkerCount() {
        return activeWorkers;
    }
    public WorkerManager(int workerCount, Integer backoffBase, Integer maxRetries) {
        this.workerCount = workerCount;

        EntityManager em = JpaUtil.getEntityManager();
        ConfigRepository repo = new ConfigRepository(em);
        this.backoffBase = (backoffBase != null)
                ? backoffBase
                : parseIntOrDefault(repo.get("backoffBase"), 2);
        this.maxRetries = (maxRetries != null)
                ? maxRetries
                : parseIntOrDefault(repo.get("maxRetries"), 3);
        em.close();
    }

    private int parseIntOrDefault(String val, int def) {
        try {
            return val != null ? Integer.parseInt(val) : def;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /** Start all worker threads */
    public void startAll() {
        running.set(true);
        for (int i = 0; i < workerCount; i++) {
            int id = i + 1;
            Thread thread = new Thread(() -> runWorker(id), "worker-" + id);
            thread.start();
            workers.add(thread);
        }
        activeWorkers = workerCount;
    }

    /** Stop all worker threads gracefully */
    public void stopAll() {
        System.out.println("🛑 Graceful shutdown initiated...");
        running.set(false);
        for (Thread t : workers) {
            try {
                t.join(); // Wait for current job to finish
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        activeWorkers = 0;
        System.out.println("✅ All workers stopped gracefully.");
    }



    /** Main worker loop */
    private void runWorker(int workerId) {
        System.out.printf("🧩 Worker-%d started.%n", workerId);
        while (running.get()) {
            EntityManager em = null;
            try {
                em = JpaUtil.getEntityManager();
                JobRepository repo = new JobRepository(em);

                JobEntity job = repo.fetchAndLockNextJob();
                if (job == null) {
                    Thread.sleep(1000);
                    continue;
                }

                System.out.printf("[Worker-%d] ⚙️  Processing job %d (%s)%n", workerId, job.getId(), job.getCommand());

                boolean success = executeJob(job.getCommand());

                if (success) {
                    repo.markCompleted(job);
                    System.out.printf("[Worker-%d] ✅ Job %d completed successfully.%n", workerId, job.getId());
                } else {

                	JobUpdateResult res = repo.markFailed(job, backoffBase, maxRetries);
                	if ("DEAD".equals(res.state)) {
                	    System.out.printf("[Worker-%d] ☠️ Job %d moved to DLQ after %d attempts.%n",
                	                      workerId, job.getId(), res.attempts);
                	} else {
                	    System.out.printf("[Worker-%d] ❌ Job %d failed (attempt %d/%d), will retry at %s.%n",
                	                      workerId, job.getId(), res.attempts, maxRetries, res.nextAttemptAt);
                	}

                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                System.err.printf("[Worker-%d] ⚠️ Unexpected error: %s%n", workerId, e.getMessage());
            } finally {
                if (em != null && em.isOpen()) em.close();
            }
        }
        System.out.printf("🧩 Worker-%d stopped.%n", workerId);
    }


    /** Executes the actual job command */
    private boolean executeJob(String command) {
        try {
            ProcessBuilder builder = new ProcessBuilder();
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                builder.command("cmd.exe", "/c", command);
            } else {
                builder.command("bash", "-c", command);
            }

            Process process = builder.start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
                 BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {

                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("[Worker] [OUT] " + line);
                }
                while ((line = errorReader.readLine()) != null) {
                    System.err.println("[Worker] [ERR] " + line);
                }
            }
            int exitCode = process.waitFor();
            return exitCode == 0;
        } catch (Exception e) {
            return false;
        }
    }
}
