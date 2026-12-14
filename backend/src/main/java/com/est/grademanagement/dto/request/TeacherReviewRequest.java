package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class TeacherReviewRequest {

    @NotNull(message = "Decision is required (ACCEPTED or REJECTED)")
    private String decision;

    private String comment;

    @DecimalMin(value = "0.0") @DecimalMax(value = "20.0")
    private BigDecimal correctedGrade;
}
