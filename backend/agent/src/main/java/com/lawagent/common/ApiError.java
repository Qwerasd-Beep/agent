package com.lawagent.common;

import java.util.List;

public record ApiError(
        String code,
        String message,
        String traceId,
        List<String> fieldErrors
) {
}
