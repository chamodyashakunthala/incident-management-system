Performance under concurrent load. I load-tested the dockerized application with k6: 50 concurrent virtual users for one minute (10 s ramp-up, 40 s steady, 10 s ramp-down), each pausing 0.5 s between requests, against a database holding about 20,000 seeded incidents. The mix was 70% incident list, 20% dashboard statistics, and 10% incident creation (each creation also clears the dashboard cache and queues a notification email). The application served 4,787 requests at about 77 requests/second with no failures. The 95th percentile response time was 47 ms for the list, 66 ms for the dashboard, and 49 ms for incident creation, against a limit of 500 ms. The slowest single request took 1.65 s. This test did not push the system to its limit: response times stayed flat, so the saturation point is higher than 77 requests/second. Everything ran on one laptop, so the numbers show order of magnitude, not production capacity.
| Endpoint | p95 (ms) | Median (ms) | Max (ms) |
|---|---|---|---|
| Incident list | 47.2 | 20.0 | 306 |
| Dashboard | 66.4 | 18.1 | 269 |
| Create incident | 48.9 | 19.8 | 359 |
| All requests | 52.8 | 19.9 | 1650 |

Requests: 4787, failed: 0 (0.00%), throughput: 77 req/s, VUs: 50 max.
Notification emails during the test: 0 "queue is full" warnings in the application log.
933 incidents were created across two runs of the test (each queues one email).
## Stress test (up to 400 virtual users)

Stages: 100, 200, then 400 users, 30 s each, pause between requests 0.1 s.
Same traffic mix: 70% list, 20% dashboard, 10% create.

| | Result |
|---|---|
| Requests | 57,792 in 2 m 40 s, about 360 req/s |
| Failed | 8 (0.01%) |
| Median response | 150.6 ms |
| p95 list / dashboard / create | 1.95 s / 1.32 s / 1.97 s |
| Slowest request | 18.45 s |
| Email queue overflows | 0 |

The 500 ms p95 limit from the first test was not met at this load.
The application did not crash, and failures stayed below 0.01%: it slowed down instead of failing.

All three endpoints slowed down together, including the cached dashboard, which suggests a shared
resource (request threads, the default 10-connection database pool, or the laptop CPU). I did not
isolate which. Everything ran on one laptop together with k6, so this is an order of magnitude and
not a capacity figure.
The application container stayed up for the whole test (no restart), and the application log
contains no ERROR, OutOfMemory or Exception lines. The cause of the 8 failed requests was not identified.