# R07 · Resource and performance checks

**IN_PROGRESS.** These are local observations under concurrent build and scanner activity. They are not a capacity recommendation. No production traffic level was provided.

The first isolated startup applied 24 Flyway migrations in 307.553 seconds. Before synthetic intake, one ready backend used 371.9 MiB, initializing replicas 72.29 and 65.29 MiB, MySQL 434.5 MiB and Redis 5.887 MiB. The initial database snapshot showed 26 connected, 2 running and peak 27 connections. Three Hikari pools allow up to 75 connections before other clients, with a local server cap of 250. These are point samples and do not establish peak JVM heap or capacity.

EXPLAIN on the event/status pending queue used idx_entry_queue and a backward index scan. Empty unique-key probes for the fixture student, selection, answer and result produced no matching constant row. Recheck on representative cardinalities. Avoid removing apparent prefix indexes without execution plans. Event/registration lists and repeated message lookups are candidates for batching and page-size profiling. The participant list defaults to 50. Spreadsheet exports, larger directory views and result summaries can still materialize large collections.

Registration file and Sheet input have a 5 MiB boundary. Intake now preflights serialized roster size against the 65,535-byte MySQL TEXT capacity. A generated overflow case following a valid row returned 400 without committing that earlier student. The normal per-row business-conflict behavior is intentional and is separate from all-or-nothing preview. Apache POI still materializes workbooks. An uploaded file's compressed size is not an expanded heap limit.

Remaining work includes a realistic private Sheet, peak workbook memory and row expansion, p95 and p99 API latency, transaction timing separate from HTTP, sustained concurrency, DB lock waits, queue saturation and notification backpressure. No synthetic throughput target or automatic pool-size increase is justified by the samples.

The Spring workflow test parsed a generated 6,208-byte workbook with 100 questions in 777 ms. This single preview checks functionality at that size. It does not bound expansion or heap cost.

## Isolated MySQL observations

Six synthetic registrations sent together across three nodes took 2,810 ms overall. Individual HTTP latencies were 486, 781, 1,405, 1,747, 2,507 and 2,810 ms. One 12-row CSV preview took 5,949 ms and committing the batch took 5,787 ms. Zero duplicate selections were found. These figures include the HTTP client and local machine contention. The first live driver timed out at 60 seconds after cross-node sign-in. The instrumented retry completed with a 90-second driver deadline. No application timeout was relaxed.

After interrupting one answer writer, the DB snapshot showed 51 connections, 2 running, peak 76 and 25 aborted clients. Memory readings were 397.7 and 483.8 MiB for the two surviving backends, 112.6 MiB for the restarting process, 441.5 MiB for MySQL and 5.227 MiB for Redis. The queue query used idx_entry_queue with a backward index scan and an estimate of 19 rows. Populated joins used uk_student_event and uk_results_attempt as single-row constant lookups. No matching constant row was found for the specific student and answer probes. These are estimates on small fixtures.

On the patched JAR the second batch of six registrations took 3,932 ms. The 12-row preview took 5,230 ms and commit took 2,189 ms. After both batches the CSV row count was 24. The first two delivery IDs corresponded to two Google registrations. The duplicate selection query returned zero. A populated attempt and question lookup used uk_attempt_question as a one-row constant lookup. Concurrent final submit took 175 ms with two successful responses and one result. This is a correctness check under variable local load, not evidence of a latency improvement.
