# Email Notifications

## Design

- Events: incident created, incident assigned, status changed.
- Recipients: reporter and assigned engineer. The person who made the change is not emailed.
- Emails are published as events and sent only after the database transaction commits.
  A rolled-back change never produces an email.
- Sending runs on a bounded pool (2 core threads, 4 max, queue of 100), separate from
  the request threads. If the queue is full, the email is dropped and logged.
- A failed email is logged and never fails the request.
- SMTP timeouts: connect 3 s, read 5 s, write 5 s.

## Why asynchronous

- Saving an incident takes about 10 to 50 ms. Sending an email takes 200 to 2000 ms.
- With a hung mail server, synchronous sending could hold one request thread per report
  for the SMTP timeout. At 10 reports per second that exhausts Tomcat's default 200 threads.

## Measurement (every email delayed by 3000 ms on purpose)

| | Time |
|---|---|
| First request after restart (cold start) | 4200 ms |
| Following 7 requests (ms) | 272, 71, 58, 50, 72, 92, 70 |
| Median of the 6 warm requests (71, 58, 50, 72, 92, 70) | 70.5 ms |

A synchronous design would take about 3070 ms per request under the same delay.
Measured with Postman on a laptop, one user. Small sample: read it as an order of magnitude.

## Known limits

- The queue is in memory. Queued emails are lost if the app restarts.
- A failed email is not retried.
- A production system would store notifications in a database table (outbox pattern)
  and retry them, or use a message broker.