package com.visitorlogbook.api;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record VisitRequestCreateRequest(
        @NotNull @Positive Long hostId,
        @NotBlank @Size(max = 255) String purpose,
        @NotNull @FutureOrPresent LocalDate visitDate) {
}
