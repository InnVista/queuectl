package com.queuectl.commands;

import com.queuectl.db.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Map;

@Command(name = "enqueue", description = "Add a new job to the queue")
public class EnqueueCommand implements Runnable {

    @Parameters(index = "0", description = "Job data in JSON format, e.g. '{\"id\":\"job1\",\"command\":\"sleep 2\"}'")
    private String jobJson;

//    @Override
//    public void run() {
//        try {
//            ObjectMapper mapper = new ObjectMapper();
//            Map<String, Object> jobData = mapper.readValue(
//            	    jobJson, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {}
//            	);
//
//
//            String jobName = (String) jobData.get("id");
//            String command = (String) jobData.get("command");
//
//            if (jobName == null || command == null) {
//                System.err.println("❌ Invalid JSON: must contain 'id' and 'command'.");
//                return;
//            }
//
//            EntityManager em = JpaUtil.getEntityManager();
//            JobRepository repo = new JobRepository(em);
//
//            JobEntity job = new JobEntity();
//            job.setName(jobName);
//            job.setCommand(command);
//            job.setState("PENDING");
//            job.setAttempts(0);
//            job.setMaxRetries(3);
//            job.setCreatedAt(Instant.now());
//            job.setUpdatedAt(Instant.now());
//
//            repo.save(job);
//            em.close();
//
//            System.out.printf("✅ Job '%s' enqueued with command: %s%n", jobName, command);
//
//        } catch (Exception e) {
//            System.err.println("❌ Failed to parse job JSON: " + e.getMessage());
//        }
//    }
    
    
    @Override
    public void run() {
        try {
            String jobName;
            String command;

            if (jobJson.trim().startsWith("{")) {
                jobJson = jobJson
                        .replaceAll("([,{]\\s*)([a-zA-Z0-9_]+)\\s*:", "$1\"$2\":")
                        .replaceAll(":\\s*([^,}]+)", ":\"$1\"");
            	System.out.println(jobJson);
                // JSON mode
                ObjectMapper mapper = new ObjectMapper();
                Map<String, Object> jobData = mapper.readValue(
                	    jobJson, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {}
                	);
                jobName = (String) jobData.get("id");
                command = (String) jobData.get("command");
            } else {
                // Plain args mode: "name command"
                String[] parts = jobJson.split(" ", 2);
                jobName = parts[0];
                command = parts.length > 1 ? parts[1] : null;
            }

            if (jobName == null || command == null) {
                System.err.println("❌ Invalid input: need job id and command.");
                return;
            }

            EntityManager em = JpaUtil.getEntityManager();
            JobRepository repo = new JobRepository(em);

            JobEntity job = new JobEntity();
            job.setName(jobName);
            job.setCommand(command);
            job.setState("PENDING");
            job.setAttempts(0);
            job.setMaxRetries(3);
            job.setCreatedAt(Instant.now());
            job.setUpdatedAt(Instant.now());

            repo.save(job);
            em.close();

            System.out.printf("✅ Job '%s' enqueued with command: %s%n", jobName, command);

        } catch (Exception e) {
            System.err.println("❌ Failed to enqueue job: " + e.getMessage());
        }
    }

    
}
