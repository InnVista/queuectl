package com.queuectl.worker;

import com.queuectl.db.*;
import jakarta.persistence.EntityManager;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

public class Worker implements Runnable {
    private final int id;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final int backoffBase; // e.g., 2

    public Worker(int id, int backoffBase) {
        this.id = id;
        this.backoffBase = backoffBase;
    }

    public void shutdown() {
        running.set(false);
    }

    @Override
    public void run() {
        System.out.printf("[worker-%d] started%n", id);
        while (running.get()) {
            EntityManager em = null;
            try {
                em = com.queuectl.db.JpaUtil.getEntityManager();
                JobRepository repo = new JobRepository(em);

                // Fetch and lock one job atomically
                JobEntity job = repo.fetchAndLockNextPendingJob();
                if (job == null) {
                    // nothing to do — sleep briefly
                    em.close();
                    Thread.sleep(1000);
                    continue;
                }

                System.out.printf("[worker-%d] processing job %d: %s%n", id, job.getId(), job.getCommand());

                boolean success = executeCommand(job.getCommand());

                // Update job status
                EntityManager em2 = com.queuectl.db.JpaUtil.getEntityManager();
                try {
                    JobRepository repo2 = new JobRepository(em2);
                    JobEntity managed = repo2.findById(job.getId());
                    if (managed == null) {
                        System.err.printf("[worker-%d] job disappeared: %d%n", id, job.getId());
                        em2.close();
                        continue;
                    }

                    if (success) {
                        managed.setState("COMPLETED");
                        managed.setUpdatedAt(Instant.now());
                        repo2.save(managed);
                        System.out.printf("[worker-%d] job %d completed%n", id, job.getId());
                    } else {
                        int attempts = managed.getAttempts() + 1;
                        managed.setAttempts(attempts);
                        managed.setUpdatedAt(Instant.now());
                        if (attempts > managed.getMaxRetries()) {
                            managed.setState("DEAD");
                            managed.setUpdatedAt(Instant.now());
                            repo2.save(managed);
                            System.out.printf("[worker-%d] job %d moved to DLQ (attempts=%d)%n", id, job.getId(), attempts);
                        } else {
                            // schedule retry with exponential backoff
                            long delaySeconds = (long) Math.pow(backoffBase, attempts);
                            managed.setNextAttemptAt(Instant.now().plusSeconds(delaySeconds));
                            managed.setState("PENDING");
                            repo2.save(managed);
                            System.out.printf("[worker-%d] job %d failed, will retry in %ds (attempts=%d)%n",
                                    id, job.getId(), delaySeconds, attempts);
                        }
                    }
                } finally {
                    if (em2 != null && em2.isOpen()) em2.close();
                }

            } catch (InterruptedException ie) {
                // shutdown requested
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                System.err.printf("[worker-%d] error: %s%n", id, e.getMessage());
                try { Thread.sleep(1000); } catch (InterruptedException ignored) { break; }
            } finally {
                if (em != null && em.isOpen()) em.close();
            }
        }
        System.out.printf("[worker-%d] stopped%n", id);
    }

    private boolean executeCommand(String command) {
        // Use a shell to execute the full string (works for simple commands)
        ProcessBuilder pb = new ProcessBuilder();
        // cross-platform: on Windows use "cmd /c", on unix use "sh -c"
        boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
        if (isWindows) pb.command("cmd.exe", "/c", command);
        else pb.command("sh", "-c", command);

        pb.redirectErrorStream(true);
        try {
            Process p = pb.start();

            // Optional: stream output to STDOUT
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.printf("[worker-%d][job] %s%n", id, line);
                }
            }

            int exit = p.waitFor();
            return exit == 0;
        } catch (Exception ex) {
            System.err.printf("[worker-%d] process error: %s%n", id, ex.getMessage());
            return false;
        }
    }
}
