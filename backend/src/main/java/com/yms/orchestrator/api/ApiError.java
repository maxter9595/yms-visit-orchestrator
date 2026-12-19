package com.yms.orchestrator.api;

import java.time.Instant;

public record ApiError(int status, String message, Instant timestamp) {
}
