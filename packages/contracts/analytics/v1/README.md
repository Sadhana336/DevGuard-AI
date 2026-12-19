# Analytics contract v1

The API owns authentication, project membership checks, and PostgreSQL reads. It calls the internal analyzer with a minimized time series only. This contract is internal between apps/api and services/analyzer; clients use the API route documented in apps/api/README.md.

## Request: POST /internal/v1/analyze

Required header: X-DevGuard-Internal-Key, shared via ANALYTICS_SERVICE_KEY. Request bodies are limited to 50,000 ordered observations and a positive range no longer than 90 days.

```json
{
  "monitorId": "baec58b7-5090-4b3d-b7a8-b779160b33d4",
  "from": "2025-01-01T00:00:00Z",
  "to": "2025-01-02T00:00:00Z",
  "checks": [
    { "checkedAt": "2025-01-01T01:00:00Z", "httpStatus": 200, "successful": true, "responseTimeMillis": 84 }
  ]
}
```

Never add target URLs, user identifiers, request configuration, request/response body content, secrets, or project metadata to this service contract.

## Response

The response includes sample count; observed-check availability/failure rate; latency sample count and average, min, max, P50, P95, P99; observed status-code counts; populated time buckets; anomalies and deterministic incident explanations. Empty ranges return dataStatus: insufficient_history and null rates/latencies rather than invented zeros or perfect availability. anomalyDataStatus remains insufficient_history until ten successful observations are available for historical latency baselines. Availability outage runs can still be flagged from three consecutive failures. Percentiles use linear interpolation (Hyndman-Fan type 7) over successful check durations. Failures still count toward availability and status distribution. Latency summaries use successful checks only. Bucket widths are five minutes up to six hours, one hour up to seven days, then six hours; empty buckets are omitted.
