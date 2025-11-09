package com.queuectl.commands;

import java.util.concurrent.atomic.AtomicReference;

import com.queuectl.db.ConfigRepository;
import com.queuectl.db.JpaUtil;
import com.queuectl.worker.WorkerManager;

import jakarta.persistence.EntityManager;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
    name = "worker",
    description = "Manage background worker processes",
    subcommands = { WorkerCommand.Start.class, WorkerCommand.Stop.class }
)
public class WorkerCommand {

    private static final AtomicReference<WorkerManager> GLOBAL_MANAGER = new AtomicReference<>();

    @Command(name = "start", description = "Start worker(s)")
    static class Start implements Runnable {
        @Option(names = "--count", description = "Number of workers to start", defaultValue = "1")
        private int count;

        @Option(names = "--backoff-base", description = "Override backoff base (exponential)", defaultValue = "0")
        private int backoffBaseOverride;

        @Override
        public void run() {
            if (GLOBAL_MANAGER.get() != null) {
                System.out.println("⚠️ Workers are already running.");
                return;
            }

            int backoffBase = 2; // default
            int maxRetries = 3;  // default
            EntityManager em = null;
            try {
                em = JpaUtil.getEntityManager();
                ConfigRepository cfgRepo = new ConfigRepository(em);

                String cfgBackoff = cfgRepo.get("backoff-base");
                String cfgRetries = cfgRepo.get("max-retries");

                if (cfgBackoff != null) backoffBase = Integer.parseInt(cfgBackoff);
                if (cfgRetries != null) maxRetries = Integer.parseInt(cfgRetries);
            } catch (Exception e) {
                System.err.println("⚠️ Could not load config; using defaults (backoffBase=2, maxRetries=3)");
            } finally {
                if (em != null && em.isOpen()) em.close();
            }

            // Allow CLI flag to override config
            if (backoffBaseOverride > 0) {
                backoffBase = backoffBaseOverride;
            }

            WorkerManager manager = new WorkerManager(count, backoffBase, maxRetries);
            GLOBAL_MANAGER.set(manager);
            manager.startAll();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n🧹 Caught Ctrl+C — stopping workers gracefully...");
                if (GLOBAL_MANAGER.get() != null) {
                    GLOBAL_MANAGER.get().stopAll();
                }
            }));

            try {
                Thread.currentThread().join();
            } catch (InterruptedException ignored) {
                // Exit normally when interrupted
            }
        }
    }

    @Command(name = "stop", description = "Stop all running workers")
    static class Stop implements Runnable {
        @Override
        public void run() {
            WorkerManager manager = GLOBAL_MANAGER.getAndSet(null);
            if (manager == null) {
                System.out.println("⚠️ No workers currently running.");
                return;
            }
            manager.stopAll();
            System.out.println("✅ Workers stopped successfully.");
        }
    }
}
