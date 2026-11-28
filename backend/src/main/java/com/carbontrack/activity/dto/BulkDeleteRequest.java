package com.carbontrack.activity.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record BulkDeleteRequest(@NotEmpty List<Long> ids) {
}
