# Design notes

## The problem

We need daily and monthly unique user counts from a stream of login events. The
naive approach is to store every login and run `COUNT(DISTINCT user_id)` at query
time, but that gets slow as the login table grows and it repeats the same work on
every read. The counts are read far more often than the underlying data changes,
so it is worth doing the deduplication once, when the login is recorded, and
keeping the reads trivial.

## Data model

Three tables.

```sql
CREATE TABLE user_logins (
    id         BIGSERIAL   PRIMARY KEY,
    user_id    UUID        NOT NULL,
    login_time TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_user_logins_time ON user_logins (login_time);

CREATE TABLE user_daily_activity (
    activity_date DATE NOT NULL,
    user_id       UUID NOT NULL,
    PRIMARY KEY (activity_date, user_id)
);

CREATE TABLE user_monthly_activity (
    activity_month DATE NOT NULL,
    user_id        UUID NOT NULL,
    PRIMARY KEY (activity_month, user_id)
);
```

`user_logins` is the raw record of what happened — one row per login. It is the
source of truth and lets us rebuild the other tables if we ever change how the
buckets are computed.

`user_daily_activity` and `user_monthly_activity` are where uniqueness is
enforced. Each holds at most one row per user per period, so "unique users on a
day" is just the number of rows for that date. `activity_month` is stored as the
first day of the month (a `DATE`) so both tables have the same shape.

## Why it is indexed this way

The composite primary keys `(activity_date, user_id)` and
`(activity_month, user_id)` do the heavy lifting:

- They guarantee uniqueness. A second login from the same user on the same day
  hits the primary key and is ignored (`INSERT ... ON CONFLICT DO NOTHING`), so
  the deduplication is enforced by the database, not by application logic that
  could race.
- Because the period column comes first, the count query
  (`WHERE activity_date = ?`) is an index range scan over a contiguous slice of
  the key — exactly the access pattern the queries use.

On `user_logins` the only secondary index is on `login_time`, which supports
time-range lookups and any later backfill or auditing. I deliberately did not add
more indexes there; it is an append-only log and extra indexes would just slow
inserts down for no query benefit.

## Write and read paths

Recording a login (`AnalyticsService.recordLogin`) does three inserts in one
transaction: append to `user_logins`, upsert into `user_daily_activity`, and
upsert into `user_monthly_activity`. Doing them together keeps the raw log and
the activity tables consistent.

Reading is a single indexed `COUNT(*)` against the relevant activity table. There
is no `DISTINCT` and no scan of the raw logins, so read cost depends on the number
of unique users in the period, not on the total number of logins.

## Time handling

Every login is bucketed in UTC (`TimeBuckets`). A login at `2026-01-31T23:59Z`
counts for Jan 31 and January; one at `2026-02-01T00:00Z` counts for Feb 1 and
February. Keeping this in one place means switching to a different reporting
timezone later is a localized change.

## Alternatives I considered

- **Count on read with `COUNT(DISTINCT)`.** Simplest to write, but every query
  rescans the login history and it degrades as data grows. Rejected because reads
  dominate.
- **A single `logins` table with a unique constraint on `(user_id, login_time)`.**
  That deduplicates identical timestamps but not "same user, same day", which is
  the actual requirement, and monthly counts would still need a distinct scan.
- **HyperLogLog / probabilistic counters.** Excellent for memory at massive scale
  but only approximate. The requirement here is exact counts, so I kept exact
  structures.

## Scaling further

The current design runs fine on a single Postgres instance for a normal login
workload: each login is a few small indexed writes, and each query is an indexed
count. This section explains, step by step, what starts to hurt as traffic grows
and what I would do about it. The steps are ordered cheapest-first — you only
reach for the later, heavier options once the earlier ones aren't enough.

### 1. Batching: the cheapest big win

Right now every login is its own HTTP request and its own database transaction.
That means one network round trip and one transaction commit per login. When
logins arrive in the thousands per second, all those tiny transactions become
the bottleneck — not because any single write is slow, but because there are so
many of them.

The fix is batching: instead of handling one login at a time, handle many at
once.

- **At the API**: add an endpoint that accepts an array of logins in a single
  request. A hundred logins then cost one round trip instead of a hundred.
- **At the database**: insert those logins with multi-row statements and JDBC
  batching (`rewriteBatchedInserts=true`) inside one transaction. One commit for
  the whole batch instead of one per row. This is often a 10x or more improvement
  in write throughput because commits and round trips are the expensive parts,
  and batching amortizes them over many rows.

Batching also pairs naturally with everything below: a queue or log hands work to
the consumer in chunks, and the consumer writes each chunk as one batch.

### 2. Precomputed counts: make reads O(1)

Today a query counts the rows in the activity table for a period. That is fast,
but its cost grows with the number of unique users in that period. If a single
day has tens of millions of unique users and you query it constantly, that count
is wasted repeated work.

The fix is to keep a running total. Add small `daily_counts` and `monthly_counts`
tables holding one number per period. When a login inserts a *new* row into the
activity table (we already know this for free — the `ON CONFLICT DO NOTHING`
tells us whether a row was actually added), increment the matching counter by
one. Reads then become a single-row lookup: O(1), no scanning. The trade-off is a
second place that has to stay correct, so the increment must happen in the same
transaction as the activity insert.

### 3. Decouple ingestion with a durable log (Kafka)

Even with batching, synchronous writes tie the client's response time to the
database. If the database is briefly slow or down, clients feel it immediately,
and a traffic spike has nowhere to go but straight at the database.

The fix is to put a durable, partitioned log — Kafka is the usual choice —
between the API and the database:

- The API's only job becomes: validate the login and append it to the log, then
  return. This is very fast and steady, so the write endpoint stays responsive
  even under bursts.
- A separate consumer service reads from the log, in batches, and applies the
  updates to Postgres. If the database slows down, events simply wait in the log
  instead of failing the caller. The log acts as a shock absorber.
- Kafka splits a topic into **partitions**, and each partition is an independent
  ordered stream that one consumer handles at a time. If we key each event by
  `user_id`, then all events for a given user always land on the same partition.
  That matters because deduplication for a user can then be done by a single
  consumer without coordinating with others. To handle more load you add more
  partitions and more consumers, and the work spreads out. This is horizontal
  scaling: capacity grows by adding machines rather than buying a bigger one.

The catch is that a log like Kafka guarantees "at least once" delivery — the same
event can be delivered twice after a retry or a crash. So every update has to be
**idempotent**: applying the same login twice must not change the answer. Our
model already has this property, because marking a user active is an upsert
(`ON CONFLICT DO NOTHING`) — doing it again is a no-op. This is the payoff of
choosing dedup-by-key from the start.

The cost of this step is real: the system becomes **eventually consistent**. A
login is counted a moment after it is accepted, not instantly, because it flows
through the log first. For analytics counts that small delay is almost always
fine.

### 4. Exact counts at huge scale with bitmaps

If a period can have hundreds of millions of unique users, storing one row per
user per day gets expensive in both space and count time. A compressed bitmap
(for example a Roaring bitmap) is a much tighter way to store "which users were
seen".

The idea: map each `user_id` to a dense integer (0, 1, 2, ...) using a small
lookup table, then keep one bitmap per period where bit N is set if user N was
seen. Recording a login is a `testAndSet` on that bit — set it if it wasn't
already set. If the bit flips from 0 to 1 it is a genuinely new unique user, so
you bump the count; if it was already 1 it is a duplicate, so you do nothing.
Reads are O(1) if you keep the running count, and the counts are still **exact**,
not estimated.

To parallelize this, split the integer id space into ranges called **bins** (say
bin 0 holds users 0–999,999, bin 1 the next million, and so on). Each bin has its
own bitmap and can be updated independently, so different workers can process
different bins at the same time with no contention. When you need the total
unique count for a period, you add up the per-bin counts. Bins also let you
change capacity without downtime: to grow, you add new bins for higher ids while
the existing bins keep serving.

I did *not* use HyperLogLog here even though it is the classic "count uniques at
scale" tool, because it only gives an approximate count. The requirement is exact
counts, so I stayed with structures that are exact.

### 5. Scaling reads and storage

- **Reads**: the query side is read-only, so it scales out with Postgres read
  replicas, and popular period counts can be cached (they only change when new
  logins arrive). With precomputed counts from step 2, reads are already tiny.
- **The raw `user_logins` table** grows forever. In production it should be
  time-partitioned (for example one partition per month) so old data can be
  dropped or archived cheaply, and so queries and inserts touch a small, recent
  partition instead of one giant table.

### Where I stopped, and why

The submitted code is step 0: plain synchronous Postgres. It meets the assignment
exactly, is easy to read, and is correct. Everything above is the ladder I would
climb as load increased — batching first (biggest gain for least effort), then
precomputed counts, then a durable log to decouple ingestion, then bitmaps and
binning only if unique counts got genuinely enormous. Each rung adds throughput
but also adds moving parts and, from step 3 on, eventual consistency, so I would
only take each step when the traffic actually justified it.
