package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AddPrerequisiteRequest {
    @NotNull
    private Long requiredModuleId;
    @NotNull
    @DecimalMin("0.0")
    @DecimalMax("20.0")
    private BigDecimal minGradeRequired;
}
