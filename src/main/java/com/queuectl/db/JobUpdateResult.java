package com.queuectl.db;

import java.time.Instant;

public class JobUpdateResult {
 public final String state; 
 public final int attempts;
 public final Instant nextAttemptAt; 

 public JobUpdateResult(String state, int attempts, Instant nextAttemptAt) {
     this.state = state;
     this.attempts = attempts;
     this.nextAttemptAt = nextAttemptAt;
 }
}
