import hmac
import json
import logging
import os

from fastapi import Depends, FastAPI, Header, HTTPException, status
from fastapi import Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

from .analytics import analyze
from .models import AnalyzeRequest, AnalyzeResponse

app = FastAPI(title="DevGuard Analytics", docs_url=None, redoc_url=None, openapi_url=None)
logger = logging.getLogger("devguard.analytics")


@app.exception_handler(RequestValidationError)
async def invalid_request_handler(request: Request, exception: RequestValidationError) -> JSONResponse:
    # Field paths help diagnose contract drift without logging values or the private metrics payload.
    issues = []
    safe_messages = {
        "Value error, time range must be timezone-aware",
        "Value error, time range must be positive and at most 90 days",
        "Value error, check timestamps must be timezone-aware and within range",
        "Value error, checks must be ordered by timestamp",
    }
    for error in exception.errors():
        field = ".".join(str(part) for part in error["loc"])
        detail = error["msg"] if error["msg"] in safe_messages else error["type"]
        issues.append(f"{field}:{detail}")
    raw = await request.body()
    json_valid = False
    top_fields: list[str] = []
    check_fields: list[str] = []
    sample_count = 0
    try:
        parsed = json.loads(raw)
        json_valid = True
        if isinstance(parsed, dict):
            top_fields = sorted(str(key) for key in parsed)
            checks = parsed.get("checks")
            if isinstance(checks, list):
                sample_count = len(checks)
                if checks and isinstance(checks[0], dict):
                    check_fields = sorted(str(key) for key in checks[0])
    except (json.JSONDecodeError, UnicodeDecodeError):
        pass
    logger.warning("Rejected analytics request: fields=%s json_valid=%s top_fields=%s check_fields=%s samples=%d content_type=%s content_length=%s transfer_encoding=%s",
                   sorted(set(issues)), json_valid, top_fields, check_fields, sample_count,
                   request.headers.get("content-type"),
                   request.headers.get("content-length"), request.headers.get("transfer-encoding"))
    return JSONResponse(status_code=422, content={"detail": "Invalid analytics request."})


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "UP"}


def require_internal_key(value: str | None = Header(default=None, alias="X-DevGuard-Internal-Key")) -> None:
    expected = os.getenv("ANALYTICS_SERVICE_KEY", "")
    if len(expected.encode("utf-8")) < 32 or value is None or not hmac.compare_digest(value, expected):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Unauthorized")


@app.post("/internal/v1/analyze", response_model=AnalyzeResponse, dependencies=[Depends(require_internal_key)])
def analyze_history(request: AnalyzeRequest) -> AnalyzeResponse:
    return analyze(request)
