package com.queuectl.commands;

import com.queuectl.db.JobEntity;
import com.queuectl.db.JobRepository;
import com.queuectl.db.JpaUtil;
import jakarta.persistence.EntityManager;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.List;

@Command(name = "list", description = "List jobs, optionally filtered by state")
public class ListCommand implements Runnable {

    @Option(names = "--state", description = "Filter jobs by state (pending, processing, completed, failed, dead)")
    private String state;

    @Override
    public void run() {
        EntityManager em = JpaUtil.getEntityManager();
        JobRepository repo = new JobRepository(em);

        List<JobEntity> jobs;

        if (state != null && !state.isBlank()) {
            jobs = repo.findByState(state.toUpperCase());
            System.out.printf("Listing jobs with state: %s%n", state.toUpperCase());
        } else {
            jobs = repo.findAll();
            System.out.println("Listing all jobs");
        }

        if (jobs.isEmpty()) {
            System.out.println("No jobs found.");
            return;
        }

        System.out.printf("%-5s %-15s %-20s %-12s %-10s %-12s %-25s%n",
                "ID", "NAME", "COMMAND", "STATE", "ATTEMPTS", "MAX_RETRIES", "UPDATED_AT");
        System.out.println("-----------------------------------------------------------------------------------------------");
        for (JobEntity job : jobs) {
            System.out.printf("%-5d %-15s %-20s %-12s %-10d %-12d %-25s%n",
                    job.getId(),
                    job.getName(),
                    job.getCommand(),
                    job.getState(),
                    job.getAttempts(),
                    job.getMaxRetries(),
                    job.getUpdatedAt());
        }

        em.close();
    }
}
