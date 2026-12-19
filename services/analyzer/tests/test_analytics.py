from datetime import datetime, timedelta, timezone
from uuid import uuid4

from analyzer.analytics import analyze, percentile
from analyzer.models import AnalyzeRequest, Check


def make_request(checks):
    start = datetime(2025, 1, 1, tzinfo=timezone.utc)
    return AnalyzeRequest(**{"monitorId": uuid4(), "from": start, "to": start + timedelta(days=1), "checks": checks})


def test_percentiles_use_linear_interpolation():
    assert percentile([1, 2, 3, 4], .50) == 2.5
    assert percentile([1, 2, 3, 4], .95) == 3.85
    assert percentile([], .99) is None


def test_empty_range_returns_insufficient_with_null_metrics():
    result = analyze(make_request([]))
    assert result.dataStatus == "insufficient_history"
    assert result.anomalyDataStatus == "insufficient_history"
    assert result.checks == 0
    assert result.availabilityPercent is None
    assert result.p95LatencyMillis is None
    assert result.buckets == []


def test_aggregates_observations_and_status_distribution():
    start = datetime(2025, 1, 1, tzinfo=timezone.utc)
    result = analyze(make_request([
        Check(checkedAt=start, httpStatus=200, successful=True, responseTimeMillis=100),
        Check(checkedAt=start + timedelta(minutes=5), httpStatus=503, successful=False, responseTimeMillis=800),
        Check(checkedAt=start + timedelta(minutes=10), httpStatus=None, successful=False, responseTimeMillis=1000),
    ]))
    assert result.dataStatus == "available"
    assert result.checks == 3
    assert result.availabilityPercent == 33.333
    assert result.failureRatePercent == 66.667
    assert result.averageLatencyMillis == 100
    assert result.statusCodeDistribution == {"200": 1, "503": 1, "no_response": 1}


def test_detects_consecutive_failures_and_latency_spike():
    start = datetime(2025, 1, 1, tzinfo=timezone.utc)
    checks = [Check(checkedAt=start + timedelta(minutes=i), httpStatus=200, successful=True,
                    responseTimeMillis=100) for i in range(11)]
    checks += [Check(checkedAt=start + timedelta(minutes=11), httpStatus=200, successful=True,
                     responseTimeMillis=1000)]
    checks += [Check(checkedAt=start + timedelta(minutes=i), httpStatus=503, successful=False,
                     responseTimeMillis=250) for i in range(12, 15)]
    result = analyze(make_request(checks))
    assert result.anomalyDataStatus == "available"
    assert {item.metric for item in result.anomalies} == {"latency", "availability"}
    assert len(result.incidentExplanations) == 2


def test_range_rejects_unsorted_samples():
    start = datetime(2025, 1, 1, tzinfo=timezone.utc)
    first = Check(checkedAt=start + timedelta(minutes=1), successful=True, responseTimeMillis=10)
    second = Check(checkedAt=start, successful=True, responseTimeMillis=10)
    try:
        make_request([first, second])
        assert False, "unsorted input must fail validation"
    except ValueError:
        pass
