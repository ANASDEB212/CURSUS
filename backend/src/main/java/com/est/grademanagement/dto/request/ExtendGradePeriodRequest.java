package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ExtendGradePeriodRequest {
    @NotNull private LocalDateTime openDate;
    @NotNull private LocalDateTime closeDate;
}
