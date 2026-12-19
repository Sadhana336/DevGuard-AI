package com.devguard.api.common;

public class AnalyticsUnavailableException extends RuntimeException {
    public AnalyticsUnavailableException() { super("Analytics service unavailable."); }
}
