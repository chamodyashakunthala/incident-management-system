# Performance Notes

## Dashboard statistics (20,000 incidents)

| | Cache miss (PostgreSQL) | Cache hit (Redis) |
|---|---|---|
| Requests | 5 | 6 |
| Times (ms) | 419, 591, 388, 128, 137 | 27, 26, 111, 21, 20, 128 |
| Median | 388 ms | 26.5 ms |
| Fastest | 128 ms | 20 ms |
| Database queries per request | 5 | 0 |

Measured with Postman on a laptop, one user, 20,000 seeded incidents.
Samples are small and noisy: read this as an order of magnitude, not a benchmark.

## Database load

- Without cache: 20 managers x 2 refreshes/min = 40 requests/min = ~200 queries/min.
- With a 60 s cache: ~1 recompute/min = ~5 queries/min (about 97% fewer).

## Failure behavior

- Redis stopped: dashboard still returns 200 from PostgreSQL (slower, about 2 s timeout per cache call).
- Redis restarted: caching resumes without restarting the app.