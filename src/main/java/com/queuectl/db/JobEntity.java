package com.queuectl.db;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "jobs")
public class JobEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(unique = true ,nullable = false)
	private String name;
	
	private String command;
	private String state; // "PENDING","PROCESSING","COMPLETED","FAILED","DEAD"

	private int attempts;
	private int maxRetries = 3; // default, can be overridden when enqueuing

	@Column(name = "created_at", updatable = false)
	private Instant createdAt = Instant.now();

	@Column(name = "updated_at")
	private Instant updatedAt = Instant.now();

	@Column(name = "next_attempt_at")
	private Instant nextAttemptAt = Instant.EPOCH; // default immediately available

	public JobEntity() {
	}

	public JobEntity(String name, String command, String state, int maxRetries) {
		this.name = name;
		this.command = command;
		this.state = state;
		this.maxRetries = maxRetries;
		this.createdAt = Instant.now();
		this.updatedAt = Instant.now();
		this.nextAttemptAt = Instant.EPOCH;
	}

	// getters & setters (omitted here for brevity — include for all fields)
	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getCommand() {
		return command;
	}

	public String getState() {
		return state;
	}

	public void setState(String state) {
		this.state = state;
	}

	public int getAttempts() {
		return attempts;
	}

	public void setAttempts(int attempts) {
		this.attempts = attempts;
	}

	public int getMaxRetries() {
		return maxRetries;
	}

	public void setMaxRetries(int maxRetries) {
		this.maxRetries = maxRetries;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	public Instant getNextAttemptAt() {
		return nextAttemptAt;
	}

	public void setNextAttemptAt(Instant nextAttemptAt) {
		this.nextAttemptAt = nextAttemptAt;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public void setName(String name) {
		this.name = name;
	}

	public void setCommand(String command) {
		this.command = command;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	@Override
	public String toString() {
		return String.format("%-5d %-20s %-30s %-12s %-7d %-7d %-25s", id, name, command, state, attempts, maxRetries,
				createdAt);
	}
}
