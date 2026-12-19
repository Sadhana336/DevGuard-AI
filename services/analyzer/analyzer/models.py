from datetime import datetime
from typing import Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, model_validator


class Check(BaseModel):
    model_config = ConfigDict(extra="forbid")

    checkedAt: datetime
    httpStatus: int | None = Field(default=None, ge=100, le=599)
    successful: bool
    responseTimeMillis: int = Field(ge=0, le=3_600_000)


class AnalyzeRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    monitorId: UUID
    from_: datetime = Field(alias="from")
    to: datetime
    checks: list[Check] = Field(max_length=50_000)

    @model_validator(mode="after")
    def validate_window_and_samples(self):
        if self.from_.tzinfo is None or self.to.tzinfo is None:
            raise ValueError("time range must be timezone-aware")
        if self.from_ >= self.to or (self.to - self.from_).total_seconds() > 90 * 86400:
            raise ValueError("time range must be positive and at most 90 days")
        if any(c.checkedAt.tzinfo is None or not self.from_ <= c.checkedAt < self.to for c in self.checks):
            raise ValueError("check timestamps must be timezone-aware and within range")
        if any(a.checkedAt > b.checkedAt for a, b in zip(self.checks, self.checks[1:])):
            raise ValueError("checks must be ordered by timestamp")
        return self


class Bucket(BaseModel):
    start: datetime
    checks: int
    successfulChecks: int | None
    availabilityPercent: float | None
    averageLatencyMillis: float | None


class Anomaly(BaseModel):
    detectedAt: datetime
    metric: Literal["availability", "latency"]
    severity: Literal["warning", "critical"]
    observedValue: float
    baselineValue: float
    explanation: str


class AnalyzeResponse(BaseModel):
    monitorId: UUID
    from_: datetime = Field(alias="from")
    to: datetime
    dataStatus: Literal["insufficient_history", "available"]
    anomalyDataStatus: Literal["insufficient_history", "available"]
    checks: int
    successfulChecks: int | None
    availabilityPercent: float | None
    failureRatePercent: float | None
    latencySampleCount: int | None
    averageLatencyMillis: float | None
    minimumLatencyMillis: int | None
    maximumLatencyMillis: int | None
    p50LatencyMillis: float | None
    p95LatencyMillis: float | None
    p99LatencyMillis: float | None
    statusCodeDistribution: dict[str, int]
    buckets: list[Bucket]
    anomalies: list[Anomaly]
    incidentExplanations: list[str]
