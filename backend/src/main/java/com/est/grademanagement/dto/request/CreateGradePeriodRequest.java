package com.est.grademanagement.dto.request;

import com.est.grademanagement.enums.GradePeriodType;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CreateGradePeriodRequest {

    @NotNull private Long semesterId;
    @NotNull private GradePeriodType type;
    @NotNull private LocalDateTime openDate;
    @NotNull private LocalDateTime closeDate;
}
