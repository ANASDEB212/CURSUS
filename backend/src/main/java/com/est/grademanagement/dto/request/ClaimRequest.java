package com.est.grademanagement.dto.request;

import com.est.grademanagement.enums.ClaimType;
import com.est.grademanagement.enums.GradePeriodType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ClaimRequest {

    @NotNull(message = "Grade ID is required")
    private Long gradeId;

    @NotNull(message = "Claim type is required")
    private ClaimType type;

    @NotNull(message = "Period type is required (NORMAL or RETAKE)")
    private GradePeriodType periodType;

    private String description;

    @DecimalMin(value = "0.0") @DecimalMax(value = "20.0")
    private BigDecimal requestedGrade;
}
