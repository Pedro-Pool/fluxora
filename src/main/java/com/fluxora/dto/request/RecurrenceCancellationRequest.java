package com.fluxora.dto.request;

import com.fluxora.enums.RecurrenceCancellationScope;
import jakarta.validation.constraints.NotNull;

public record RecurrenceCancellationRequest(

        @NotNull(message = "Cancellation scope is mandatory")
        RecurrenceCancellationScope scope
) {
}
