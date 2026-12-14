package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class UpdateGradeRequest {

    @DecimalMin(value = "0.0", message = "CC grade must be >= 0")
    @DecimalMax(value = "20.0", message = "CC grade must be <= 20")
    private BigDecimal ccGrade;

    @DecimalMin(value = "0.0", message = "TP grade must be >= 0")
    @DecimalMax(value = "20.0", message = "TP grade must be <= 20")
    private BigDecimal tpGrade;

    @DecimalMin(value = "0.0", message = "EF grade must be >= 0")
    @DecimalMax(value = "20.0", message = "EF grade must be <= 20")
    private BigDecimal efGrade;
}
