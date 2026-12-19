from collections import defaultdict
from datetime import datetime, timedelta
from statistics import median

from .models import AnalyzeRequest, AnalyzeResponse, Anomaly, Bucket


def percentile(values: list[int], p: float) -> float | None:
    """Linear interpolation on sorted observations (Hyndman-Fan type 7)."""
    if not values:
        return None
    ordered = sorted(values)
    position = (len(ordered) - 1) * p
    low = int(position)
    high = min(low + 1, len(ordered) - 1)
    return round(ordered[low] + (ordered[high] - ordered[low]) * (position - low), 3)


def _bucket_width(window: timedelta) -> timedelta:
    if window <= timedelta(hours=6):
        return timedelta(minutes=5)
    if window <= timedelta(days=7):
        return timedelta(hours=1)
    return timedelta(hours=6)


def analyze(request: AnalyzeRequest) -> AnalyzeResponse:
    checks = request.checks
    count = len(checks)
    success_count = sum(c.successful for c in checks)
    availability = round(success_count * 100 / count, 3) if count else None
    latencies = [c.responseTimeMillis for c in checks if c.successful]
    statuses: dict[str, int] = defaultdict(int)
    for check in checks:
        statuses[str(check.httpStatus) if check.httpStatus is not None else "no_response"] += 1

    width = _bucket_width(request.to - request.from_)
    groups: dict[datetime, list] = defaultdict(list)
    for check in checks:
        elapsed = (check.checkedAt - request.from_).total_seconds()
        offset = int(elapsed // width.total_seconds()) * width.total_seconds()
        groups[request.from_ + timedelta(seconds=offset)].append(check)
    buckets = []
    for start, group in sorted(groups.items()):
        successes = sum(c.successful for c in group)
        good_latency = [c.responseTimeMillis for c in group if c.successful]
        buckets.append(Bucket(start=start, checks=len(group), successfulChecks=successes,
                              availabilityPercent=round(successes * 100 / len(group), 3),
                              averageLatencyMillis=round(sum(good_latency) / len(good_latency), 3)
                              if good_latency else None))

    anomalies: list[Anomaly] = []
    run: list = []
    for check in checks:
        if not check.successful:
            run.append(check)
        else:
            if len(run) >= 3:
                latest = run[-1].httpStatus if run[-1].httpStatus is not None else "no response"
                anomalies.append(Anomaly(detectedAt=run[-1].checkedAt, metric="availability",
                    severity="critical", observedValue=0.0, baselineValue=100.0,
                    explanation=f"{len(run)} consecutive monitor checks failed; the latest observed status was {latest}."))
            run = []
    if len(run) >= 3:
        latest = run[-1].httpStatus if run[-1].httpStatus is not None else "no response"
        anomalies.append(Anomaly(detectedAt=run[-1].checkedAt, metric="availability", severity="critical",
            observedValue=0.0, baselineValue=100.0,
            explanation=f"{len(run)} consecutive monitor checks failed; the latest observed status was {latest}."))

    # Compare each latency only to the ten immediately preceding successful checks.
    prior: list[int] = []
    for check in checks:
        if check.successful:
            if len(prior) >= 10:
                baseline = median(prior[-10:])
                mad = median([abs(value - baseline) for value in prior[-10:]])
                threshold = baseline + max(3 * 1.4826 * mad, baseline * 0.5, 100.0)
                if check.responseTimeMillis > threshold:
                    anomalies.append(Anomaly(detectedAt=check.checkedAt, metric="latency",
                        severity="critical" if check.responseTimeMillis > baseline * 3 else "warning",
                        observedValue=float(check.responseTimeMillis), baselineValue=float(baseline),
                        explanation=f"Response latency rose to {check.responseTimeMillis} ms from a prior "
                        f"10-check median of {baseline:g} ms."))
            prior.append(check.responseTimeMillis)

    return AnalyzeResponse(monitorId=request.monitorId, **{"from": request.from_}, to=request.to,
        dataStatus="available" if count else "insufficient_history",
        anomalyDataStatus="available" if len(latencies) >= 10 else "insufficient_history", checks=count,
        successfulChecks=success_count if count else None, availabilityPercent=availability,
        failureRatePercent=round((count - success_count) * 100 / count, 3) if count else None,
        latencySampleCount=len(latencies) if count else None,
        averageLatencyMillis=round(sum(latencies) / len(latencies), 3) if latencies else None,
        minimumLatencyMillis=min(latencies) if latencies else None, maximumLatencyMillis=max(latencies) if latencies else None,
        p50LatencyMillis=percentile(latencies, .50), p95LatencyMillis=percentile(latencies, .95),
        p99LatencyMillis=percentile(latencies, .99), statusCodeDistribution=dict(sorted(statuses.items())),
        buckets=buckets, anomalies=anomalies, incidentExplanations=list(dict.fromkeys(a.explanation for a in anomalies)))
