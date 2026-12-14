package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class RetakeGradeRequest {

    @NotNull(message = "Retake grade is required")
    @DecimalMin(value = "0.0", message = "Retake grade must be >= 0")
    @DecimalMax(value = "20.0", message = "Retake grade must be <= 20")
    private BigDecimal retakeGrade;
}
