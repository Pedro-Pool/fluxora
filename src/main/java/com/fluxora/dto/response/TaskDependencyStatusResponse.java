package com.fluxora.dto.response;

public record TaskDependencyStatusResponse(
        Long taskId,
        boolean blocked,
        long totalDependencies,
        long pendingDependencies
) {
}
