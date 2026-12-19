from datetime import datetime, timedelta, timezone

from fastapi.testclient import TestClient

from analyzer.main import app

client = TestClient(app)


def test_health_does_not_need_internal_secret():
    assert client.get("/health").json() == {"status": "UP"}


def test_internal_endpoint_requires_secret(monkeypatch):
    monkeypatch.setenv("ANALYTICS_SERVICE_KEY", "x" * 32)
    start = datetime.now(timezone.utc)
    body = {"monitorId": "baec58b7-5090-4b3d-b7a8-b779160b33d4", "from": start.isoformat(),
            "to": (start + timedelta(hours=1)).isoformat(), "checks": []}
    assert client.post("/internal/v1/analyze", json=body).status_code == 401
    response = client.post("/internal/v1/analyze", json=body,
                           headers={"X-DevGuard-Internal-Key": "x" * 32})
    assert response.status_code == 200
    assert response.json()["dataStatus"] == "insufficient_history"


def test_invalid_internal_request_returns_generic_error_without_values(monkeypatch):
    monkeypatch.setenv("ANALYTICS_SERVICE_KEY", "x" * 32)
    response = client.post("/internal/v1/analyze", json={"privateValue": "do-not-echo"},
                           headers={"X-DevGuard-Internal-Key": "x" * 32})
    assert response.status_code == 422
    assert response.json() == {"detail": "Invalid analytics request."}
    assert "do-not-echo" not in response.text
