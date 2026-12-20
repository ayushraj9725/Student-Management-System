# Communication Module — Fast Delivery, Low-Power Chunked Fan-Out, and Kafka / WebSocket Decisions

**Module:** `COMMUNICATION`
**Category:** Technical Discussion & Engineering Trade-Off Record
**Related Docs:** `docs/communication/architecture/01_communication_base_architecture_and_schema.md`, `docs/technical_discussions/02_concurrency_threads_and_executor_architecture.md`

---

## 1. Core Engineering Questions Addressed

1. **How do we resolve recipients and fan out notifications fast without loading thousands of users into RAM or overloading PostgreSQL?**
2. **How do we dispatch external messages (Email now; WhatsApp/SMS later) fast without exhausting CPU, threads, or database connections?**
3. **Should we use Apache Kafka or not?**
4. **Should we use WebSockets or not?**

---

## 2. Fast, Low-Power Recipient Resolution & Fan-Out (Never Load All at Once!)

### 2.1 The Anti-Pattern We Explicitly Forbid
```java
// BAD: Loads 5,000 full JPA entities into JVM heap + fires 5,000 individual INSERTs!
List<Membership> all = membershipRepository.findAllByOrganizationId(orgId);
for (Membership m : all) {
    notificationRepository.save(new UserNotification(...));
}
```
On Neon cloud PostgreSQL (~15ms network round-trip per query), 5,000 single `INSERT`s take **~75 seconds** and spike JVM memory and GC pauses.

### 2.2 Five Production Techniques We Use Instead

#### Technique 1: Keyset (Cursor) Chunking — Never `findAll()`, Never `OFFSET`
Instead of loading the whole school or using slow `OFFSET` pagination ($O(N^2)$ scan), the `AudienceResolver` streams recipients in fixed chunks of **200** using **Keyset Pagination**:
```sql
SELECT m.id AS cursor_id, u.id AS user_id, u.full_name, u.email
FROM memberships m
JOIN users u ON u.id = m.user_id
WHERE m.organization_id = :orgId
  AND m.status = 'ACTIVE'
  AND m.id > :lastCursorId
ORDER BY m.id ASC
LIMIT 200;
```
- **Constant Speed ($O(1)$):** Chunk #25 (rows 4,800–5,000) is just as fast (`< 3ms`) as Chunk #1 because PostgreSQL jumps directly via B-tree index on `(organization_id, id)`.
- **Constant Low RAM:** Only **200 lightweight rows** exist in memory at any moment—whether the school has 100 or 20,000 users!

#### Technique 2: Lightweight DTO Projections (Zero Hibernate Entity Overhead)
- Never load full JPA entities (`User`, `Membership`, `Role`) during fan-out.
- Project only the exact 4 columns needed into a Java `record AudienceRecipient(Long cursorId, Long userId, String fullName, String email, String phone)`.
- Cuts JVM heap usage by **~75%** and avoids Hibernate 1st-level cache bloat and dirty-checking CPU overhead.

#### Technique 3: Single-Round-Trip Bulk Inserts (100× Faster on Neon Cloud)
- **Critical Spring/Hibernate Gotcha:** When primary keys use `GenerationType.IDENTITY` (`BIGSERIAL`), Hibernate **silently disables JDBC batching** and sends 1 SQL `INSERT` per row!
- **Solution:** Use Spring `JdbcTemplate` with PostgreSQL `UNNEST(...)` (or multi-value `INSERT ... ON CONFLICT DO NOTHING`) to insert **200 inbox rows in ONE single SQL round-trip**:
  ```sql
  INSERT INTO comm_user_notifications
      (organization_id, recipient_user_id, source_type, source_id, title, message, category, priority, action_url, is_read, created_at, updated_at)
  SELECT
      :orgId, r.user_id, 'ANNOUNCEMENT', :announcementId, :title, :message, :category, :priority, :actionUrl, FALSE, NOW(), NOW()
  FROM UNNEST(:userIds::bigint[]) AS r(user_id)
  ON CONFLICT (organization_id, source_type, source_id, recipient_user_id)
      WHERE source_type = 'ANNOUNCEMENT' AND source_id IS NOT NULL
  DO NOTHING;
  ```
- **Performance Impact:** 2,000 recipients = **10 chunks × ~20ms = ~200ms total** (vs. 30+ seconds with `saveAll()`), and `ON CONFLICT DO NOTHING` makes retries 100% idempotent!

#### Technique 4: Resumable Checkpoint Cursor in Outbox Job
- After each chunk of 200 commits, update `last_cursor_id` inside `comm_outbox_jobs.payload_json`.
- If the server restarts mid-broadcast at recipient #1,400, the worker resumes cleanly from `#1,401`—zero wasted work, zero missed recipients, zero duplicates.

#### Technique 5: Never Hold a DB Connection Open During External I/O
- **Strict Rule:** HikariCP DB connections are scarce (~10–20 connections on Neon/RDS). External HTTP calls to Brevo / WhatsApp / SMS take 150–600ms each.
- **Execution Pattern:**
  1. **Short TX 1 (~5ms):** Claim outbox job batch (`SKIP LOCKED`) → close/return DB connection immediately.
  2. **No DB Connection Held (~200ms):** Dispatch Email via Brevo HTTPS API (using HTTP Keep-Alive connection pooling + Java 21 Virtual Threads bounded by a `Semaphore(10)` so we get 10× parallel speed without tripping provider `429` rate limits).
  3. **Short TX 2 (~5ms):** Mark outbox job `COMPLETED` (or schedule backoff retry) and update `comm_delivery_logs`.


---

## 3. Decision: Should We Use Apache Kafka? — **NO (Use PostgreSQL Outbox Now → AWS SQS Later)**

### 3.1 Why Big Tech Uses Kafka
Companies like Uber, LinkedIn, and Netflix use Kafka when they have:
- **100,000+ events per second**,
- **20+ independent microservices** all subscribing to the same event stream, and
- Event replay / real-time data-lake streaming requirements.

### 3.2 Why Kafka Is the Wrong Tool for Us Today (and Even at 500 Schools)
1. **High Cost & Ops Overhead:** Managed Kafka (AWS MSK / Confluent) starts at **$150–$500+/month** plus broker monitoring, partition rebalancing, dead-letter topic wiring, and schema evolution overhead.
2. **Dual-Write Bug Still Requires an Outbox:** Even WITH Kafka, you *still* need a PostgreSQL Outbox table to guarantee atomicity between DB writes and Kafka publishes!
3. **Workload Reality:** Even 500 active schools sending 5,000 notifications/day = ~2.5M/day = **~30 notifications/second average** (bursting to a few hundred/sec at morning attendance). PostgreSQL + `SKIP LOCKED` handles thousands of jobs/sec effortlessly.

### 3.3 The Smart Upgrade Path (Zero Rewrite)

| Stage | Queue Technology | Monthly Infra Cost | Why It Fits |
| :--- | :--- | :--- | :--- |
| **Now (1–150 schools)** | **PostgreSQL Transactional Outbox** (`comm_outbox_jobs` + `SKIP LOCKED`) | **$0 extra** | ACID with business data, multi-instance safe, zero new infra |
| **Scale (150–1,000+ schools)** | **AWS SQS** (Standard / FIFO + DLQ) | **~$0.40 per 1M messages** (nearly free!) | Serverless, infinite burst buffering, built-in DLQ & visibility timeout, zero broker maintenance |
| **Hyper-Scale (Multi-product event platform)** | **Kafka / AWS MSK** | $300+/mo | Only when 10+ independent microservices need event-stream replay |

> **Verdict:** **Skip Kafka.** Build on PostgreSQL Outbox behind an internal dispatcher interface so switching to **AWS SQS** later is a 1-class swap.

---

## 4. Decision: Should We Use WebSockets? — **NO (Use Smart Polling Now → SSE Later)**

### 4.1 Why WebSockets Are Overkill (and Problematic) for a Notification Bell
1. **Wrong Directionality:** WebSockets are designed for **bidirectional, sub-50ms interactive traffic** (two-way chat, multiplayer games, collaborative editing). Our Notification Bell is **one-way (Server → Browser)**.
2. **Proxy & Hosting Friction:** Next.js on Vercel (serverless) does not natively proxy persistent WebSocket connections; Render/ECS load balancers require sticky sessions, WebSocket timeouts, and ping/pong heartbeats.
3. **Hidden Memory & Redis Tax:** 5,000 open idle teacher/parent tabs = 5,000 persistent TCP sockets consuming server RAM. The moment you run **2 backend instances**, WebSockets **force you to pay for and operate Redis Pub/Sub** just to route a bell update to the right server pod!

### 4.2 Comparison: Smart Polling vs. SSE vs. WebSockets

| Criteria | **Smart Polling (v1 Choice)** | **SSE — Server-Sent Events (Phase 2 Choice)** | **WebSockets (Only for Future Live Chat)** |
| :--- | :--- | :--- | :--- |
| **Direction** | Request/Response (tiny ~50B JSON) | Server → Browser (1-way push) | Bidirectional (2-way) |
| **Delivery Latency** | Instant on route change / tab focus; 45–60s idle | Real-time (< 500ms) | Real-time (< 100ms) |
| **Vercel / Cloudflare / Render Compatibility** | **100% Seamless** | Good (direct backend URL / HTTP/2) | Complex (needs dedicated WS routing + sticky sessions) |
| **Idle Server Power / RAM** | **Near-Zero** (stateless HTTP) | Low-Medium (open HTTP stream) | High (stateful WS frames + heartbeats) |
| **Multi-Instance Needs Redis?** | **No** | Yes (for cross-pod fan-out) | Yes (mandatory) |
| **Battery / Browser CPU** | **Very Low** (pauses when tab is hidden!) | Low | Medium (constant heartbeats) |

### 4.3 How We Make Smart Polling Feel Instant & Ultra-Light
1. **Dedicated Ultra-Tiny Endpoint:** `GET /api/v1/{slug}/notifications/unread-count` hits the tiny PostgreSQL partial index `idx_comm_inbox_unread_partial` (`WHERE is_read = FALSE`) — `< 1ms` DB execution, returns ~40 bytes: `{"unreadCount": 3, "latestId": 9821}`.
2. **Visibility-Aware Frontend Hook:**
   - Polls every **45–60 seconds ONLY when `document.visibilityState === 'visible'`** (0 requests when the user switches tabs or locks their laptop!).
   - Immediately refreshes on **window focus**, **route navigation**, or after the user performs an action.
   - Only fetches the full notification list when the user actually clicks the Bell icon!
3. **Future Upgrade to SSE:** If schools later request instant sub-second toast alerts while a tab sits idle, we add a single `GET /api/v1/{slug}/notifications/stream` **SSE (`SseEmitter`)** endpoint—still **without** needing WebSockets!

---

## 5. Final Recommended Technology Stack for `COMMUNICATION` v1

| Layer | Technology Chosen | Why |
| :--- | :--- | :--- |
| **Recipient Fetching** | **Keyset (Cursor) Chunking (200/batch) + Read-Only DTO Projection** | Constant $O(1)$ speed & tiny fixed RAM even for 20,000-user campuses |
| **In-App Fan-Out Write** | **PostgreSQL `UNNEST` Single-Round-Trip Bulk `INSERT ... ON CONFLICT DO NOTHING`** | ~100× faster than JPA `saveAll()` on Neon cloud; 100% retry-safe |
| **Reliable Async Queue** | **PostgreSQL Transactional Outbox (`FOR UPDATE SKIP LOCKED`) + `AFTER_COMMIT` Fast-Path** | Zero lost/phantom messages, multi-instance safe, **$0 extra infra**, clean path to AWS SQS |
| **External Delivery Speed** | **Dedicated Bounded Executor + Java 21 Virtual Threads + `Semaphore` Rate Limiter + Brevo HTTPS Keep-Alive** | High throughput with zero DB-connection starvation and zero noisy-neighbor impact on OTP logins |
| **Browser Bell Updates** | **Visibility-Aware Smart Polling (`unread-count` partial index)** | Zero persistent sockets, near-zero CPU/RAM, seamless on Vercel/Render/AWS, clean path to SSE |
| **Kafka / WebSockets?** | **Explicitly NO for v1** | Avoids $200–$600/mo infra + Redis/broker complexity we do not need |
