# Communication Module — Capacity Planning & 100-School Scale Math Estimation

**Module:** `COMMUNICATION`  
**Category:** Technical Discussion & Capacity Engineering Record  
**Related Docs:**  
- `docs/communication/architecture/01_communication_base_architecture_and_schema.md`  
- `docs/communication/technical_discussions/01_fast_delivery_chunked_fanout_and_kafka_websocket_tradeoffs.md`  
- `docs/testing/01_performance_benchmarking_and_observability_playbook.md`

---

## 1. Capacity Envelope (100+ Schools Without Kafka, Redis, or WebSockets)

| Capacity Dimension | Comfortable Sweet Spot | Safe Upper Ceiling (Same v1 Stack) |
| :--- | :--- | :--- |
| **Active Tenants (Schools / Colleges)** | **100 schools** | **100 – 200 schools** |
| **Users per Tenant** *(Staff + Students + Parents)* | **1,000 – 2,500 users / school** | **Up to 5,000 users / school** |
| **Total Registered Users** | **100,000 – 250,000 users** | **Up to 500,000 users** |
| **Peak Concurrent Visible Browser Tabs (5%–10%)** | **5,000 – 10,000 active tabs** | **Up to 20,000 active tabs** |

---

## 2. Step-by-Step Engineering Math

### 2.1 In-App Broadcast Fan-Out Math (Keyset Chunking + `UNNEST` Bulk Insert)
- **Peak Burst Scenario:** 10 schools simultaneously publish a school-wide circular to **2,000 users each** (`20,000` inbox rows).
- **SQL Round-Trips:** `20,000 rows ÷ 200 rows/chunk = 100 bulk INSERT statements`.
- **Execution Time:** At ~20ms per `UNNEST` bulk insert on cloud PostgreSQL:
  - Sequential: `100 × 20ms = 2.0 seconds`
  - Across 4 worker threads: **`~0.5 – 0.8 seconds`** total for all 20,000 rows!
- **Single 5,000-User College Broadcast:** `5,000 ÷ 200 = 25 chunks × 20ms = ~0.5 seconds`.
- **JVM Heap Footprint:** `4 workers × 200 lightweight DTO projections × ~250 bytes ≈ 200 KB` (well under **2 MB** peak heap—constant regardless of campus size).

### 2.2 Notification Bell Smart Polling Math (`GET /notifications/unread-count`)
- **Client Policy:** Poll every **60s with random jitter (50–70s)** ONLY while `document.visibilityState === 'visible'` (0 requests for hidden/idle tabs).
- **Request Rate (QPS):**
  - 5,000 active visible tabs → `5,000 ÷ 60 = ~83 req/sec`
  - 10,000 active visible tabs → `10,000 ÷ 60 = ~167 req/sec`
  - 20,000 active visible tabs → `20,000 ÷ 60 = ~333 req/sec`
- **Database Execution Cost:** Query hits partial index `idx_comm_inbox_unread_partial` (`WHERE is_read = FALSE`) → **`~1–2 ms` per query**, payload ~40 bytes (`{"unreadCount": 3, "latestId": 9821}`).
- **DB Headroom:** A 2 vCPU / 4 GB PostgreSQL instance (Neon Scale / AWS RDS `db.t4g.medium`) sustains **1,000–2,000+ indexed reads/sec**, meaning 167 req/sec consumes **< 15% DB capacity**.

### 2.3 External Email Sync Throughput Math (Real Bottleneck = Email Provider!)
- **Backend Dispatch Capacity:** Using Brevo/SES HTTPS Keep-Alive (`~150 ms` average RTT) with `Semaphore(10)` concurrent outbound calls:
  - Throughput = `10 ÷ 0.15s ≈ 66 emails/sec` = **`~3,900 emails/min`** = **`~230,000 emails/hour`** per backend instance.
- **DB Connection Cost:** **Zero DB connections held during HTTP I/O** (claim batch in 5ms TX → release HikariCP connection → HTTP send → update status in 5ms TX).
- **Provider Scaling Tiers (What Actually Limits Email Speed):**

| Email Provider Tier | Effective Limit | Recommended Stage |
| :--- | :--- | :--- |
| Gmail SMTP / Brevo Free | 300–500 emails/day | **Dev / Staging ONLY** |
| Brevo Paid Starter / Business | 20k–300k+ emails/mo (~10–50/sec) | **1 – 30 live schools** |
| **AWS SES** (`~$0.10 / 1,000 emails`) | 50–200+ emails/sec (scalable) | **30 – 500+ live schools** |

### 2.4 Database Storage & Index Memory Math
- **Row Budget (`comm_user_notifications`):** ~500 bytes/row (data + B-tree indexes).
- **Monthly Volume (100 schools × 2,000 users × 30 notifications/mo):** `6,000,000 rows/month ≈ 3.0 GB/month`.
- **Steady-State Size (With Retention Cron):**
  - `comm_outbox_jobs` (7-day cleanup of `COMPLETED` rows) → stays **`< 100 MB`**.
  - `comm_user_notifications` (180-day cleanup of `is_read = TRUE` rows) → stabilizes at **`~15–20 GB`**.
  - Partial Index `idx_comm_inbox_unread_partial` (only unread rows, ~5–10% of table) → stays **`< 200 MB`** (fits entirely in PostgreSQL shared buffers!).

---

## 3. Stability Guarantees & Required Production Infrastructure

### 3.1 Guaranteed by Architecture (Structural)
1. **Strict Tenant Isolation:** Every query, outbox job, worker thread (`try / finally { TenantContextHolder.clear(); }`), and `AudienceResolver` enforces `organization_id`.
2. **Zero Lost / Phantom Messages:** Transactional Outbox commits atomically with business records; server restarts resume from `last_cursor_id` with `ON CONFLICT DO NOTHING` deduplication.
3. **Zero Login/OTP Starvation:** Isolated `communicationTaskExecutor` + per-tenant fair cap (max 20 external sends per tenant per poll tick) protects all other schools during large broadcasts.
4. **External Provider Fault Isolation:** Brevo/SES outages never block In-App notifications or roll back business transactions; failed sends retry (`1m → 5m → DEAD_LETTER`) and surface in Delivery Logs.

### 3.2 Infrastructure Tiers Needed to Sustain Those Guarantees

| Growth Stage | Backend Compute | PostgreSQL Database | External Email | Est. Monthly Infra |
| :--- | :--- | :--- | :--- | :--- |
| **1 – 15 Schools** | 1× 1 vCPU / 1–2 GB RAM (Render Standard) | Neon Launch (0.5–1 CU) | Brevo Paid Starter | ~$35 – $60 / mo |
| **50 – 100 Schools** | **2× 1 vCPU / 2 GB RAM** (AWS ECS Fargate — `SKIP LOCKED` safe) | **2 vCPU / 4 GB RAM** (AWS RDS `db.t4g.medium` or Neon Scale) | **AWS SES** | ~$110 – $180 / mo |
| **150+ Schools / 500k+ Users** | 3–4× ECS tasks + swap Outbox poller → **AWS SQS** | RDS `db.t4g.large` + monthly partition on `comm_user_notifications` | AWS SES + WhatsApp/SMS adapters | Scales linearly with tenant revenue |

---

## 4. Mandatory Pre-Scale Verification Checklist
Before onboarding > 25 live schools, run a benchmark per `docs/testing/01_performance_benchmarking_and_observability_playbook.md`:
- [ ] Simulate 100 tenants × 2,000 users and verify `GET /notifications/unread-count` stays `< 15ms` P95 under 200 req/sec.
- [ ] Simulate 10 simultaneous 2,000-user broadcasts and confirm zero HikariCP connection timeouts and zero delay on IAM OTP dispatch.
- [ ] Verify nightly cleanup jobs prune `comm_outbox_jobs` (> 7 days) and read `comm_user_notifications` (> 180 days).
