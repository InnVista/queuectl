# 🧩 **QueueCtl** — CLI-Based Background Job Queue System

A minimal, production-grade **Java CLI job queue system** that manages background jobs, supports retries with **exponential backoff**, and maintains a **Dead Letter Queue (DLQ)** for failed jobs.  

Built using:
- **Java + Hibernate (JPA)** for persistence  
- **H2** (or MySQL/PostgreSQL) for database  
- **Picocli** for CLI interface  

---

## 🎯 **Objective**

QueueCtl is a **CLI-first job queue** designed to simulate real-world systems like AWS SQS, Celery, or Sidekiq —  
but entirely runnable as a standalone Java app.

---

## ⚙️ **Features**

| Feature | Description |
|----------|--------------|
| ✅ **Enqueue Jobs** | Add background jobs via CLI |
| ✅ **Worker Processes** | Run one or more concurrent workers |
| ✅ **Exponential Backoff** | Retries increase delay exponentially |
| ✅ **Dead Letter Queue (DLQ)** | Automatically moves permanently failed jobs |
| ✅ **Persistent Storage** | All jobs and config stored in database |
| ✅ **Configurable Settings** | CLI-based configuration for retry/backoff |
| ✅ **Graceful Shutdown** | Stops workers cleanly without losing jobs |
| ✅ **Multi-Instance Safe** | DB locking prevents duplicate processing |


---

## 🧩 **Job Model**

```json
{
  "id": 1,
  "name": "job1",
  "command": "echo 'Hello World'",
  "state": "PENDING",
  "attempts": 0,
  "maxRetries": 3,
  "createdAt": "2025-11-04T10:30:00Z",
  "updatedAt": "2025-11-04T10:30:00Z"
}
```

### Job States
| State | Description |
|--------|--------------|
| `PENDING` | Waiting for worker |
| `PROCESSING` | Currently being executed |
| `FAILED` | Failed but retryable |
| `COMPLETED` | Successfully executed |
| `DEAD` | Moved to Dead Letter Queue |

---

## 🧰 **CLI Commands**

### 🗾 Enqueue Jobs
Add a new background job to the queue:

```bash
java -jar target/queuectl-jar-with-dependencies.jar enqueue "{\"name\":\"job1\",\"command\":\"echo Hello\"}"
```

---

### ⚙️ Start Workers
Start one or more workers:

```bash
java -jar target/queuectl-jar-with-dependencies.jar worker start --count 3
```

Stop all running workers gracefully:
```bash
java -jar target/queuectl-jar-with-dependencies.jar worker stop
```

---

### 📋 List Jobs
List all jobs or filter by state:

```bash
java -jar target/queuectl-jar-with-dependencies.jar list
```

---

### 🧩 Dead Letter Queue (DLQ)
View or retry DLQ jobs:

```bash
# List all dead jobs
java -jar target/queuectl-jar-with-dependencies.jar dlq list

# Retry a dead job
java -jar target/queuectl-jar-with-dependencies.jar dlq retry job1
```

---

### 🧠 Configuration
Manage retry and backoff behavior:

```bash
# Show current configuration
java -jar target/queuectl-jar-with-dependencies.jar config show

# Set max retries
java -jar target/queuectl-jar-with-dependencies.jar config set max-retries 5

# Set backoff base
java -jar target/queuectl-jar-with-dependencies.jar config set backoff-base 3

# Reset configuration
java -jar target/queuectl-jar-with-dependencies.jar config reset
```

---

### 📊 Status
Show job counts and worker summary:

```bash
java -jar target/queuectl-jar-with-dependencies.jar status
```

Example Output:
```
📊 Queue Status:
  Pending: 3
  Processing: 1
  Completed: 10
  Failed: 2
  Dead: 4
  Active Workers: 3
```

---

## 💮 **Persistence**

- Uses **H2 Database** by default (file-based)
- Automatically stores jobs and config in `./queuectl_db.mv.db`
- Can be swapped with MySQL/PostgreSQL by updating `persistence.xml`

---

## 🔄 **Retry Mechanism**

Retry delay = `base ^ attempts`  
Example (base = 2):
| Attempt | Delay (s) |
|----------|------------|
| 1 | 2 |
| 2 | 4 |
| 3 | 8 |
| 4 | 16 |

After exceeding `maxRetries`, the job is moved to DLQ.

---

## 🧪 **Testing Scenarios**

| Scenario | Expected Outcome |
|-----------|------------------|
| ✅ Job completes normally | State → `COMPLETED` |
| ❌ Invalid command | Retries → DLQ after max retries |
| ⚙️ Multiple workers | Each job processed once |
| 🔁 Retry timing | Exponential delay applied correctly |
| 💾 Restart system | Jobs and config persist |
| 🧠 DLQ retry | Moves job back to `FAILD` |
| ⚙️ Config change | Workers use updated values |

---

## 🏧 **Setup Instructions**

### 1️⃣ Build
```bash
mvn clean package
```

### 2️⃣ Run CLI
```bash
java -jar target/queuectl-jar-with-dependencies.jar
```

### 3️⃣ Example Workflow
```bash
# Enqueue a few jobs
java -jar target/queuectl-jar-with-dependencies.jar enqueue "{\"name\":\"job1\",\"command\":\"echo Hello\"}"
java -jar target/queuectl-jar-with-dependencies.jar enqueue "{\"name\":\"job2\",\"command\":\"exit 1\"}"

# Start 2 workers
java -jar target/queuectl-jar-with-dependencies.jar worker start --count 2

# Check DLQ
java -jar target/queuectl-jar-with-dependencies.jar dlq list
```

---

## 🧩 **Tech Stack**

| Component | Library |
|------------|----------|
| CLI | [Picocli](https://picocli.info/) |
| ORM | [Hibernate JPA](https://hibernate.org/) |
| DB | H2 (default) / MySQL / PostgreSQL |
| Build | Maven |
| Language | Java 17+ |

---

## ⚙️ **Configuration Table**

| Key | Description | Default |
|-----|--------------|----------|
| `maxRetries` | Max retry attempts before moving to DLQ | 3 |
| `backoffBase` | Base for exponential retry delay | 2 |

---

## 🧱 **Project Structure**

```
src/
 ├─ main/java/com/queuectl/
 │   ├─ commands/      → CLI command handlers
 │   ├─ db/            → JPA entities & repositories
 │   ├─ worker/        → Worker manager logic
 │   └─ QueueCtl.java  → CLI entry point
 └─ resources/
     └─ META-INF/persistence.xml
```


## 🧑‍💻 **Author**

**Adityan P K**  

