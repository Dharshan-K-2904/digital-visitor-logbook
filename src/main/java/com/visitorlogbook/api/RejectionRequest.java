package com.visitorlogbook.api;

import jakarta.validation.constraints.Size;

public record RejectionRequest(@Size(max = 255) String reason) {
}
