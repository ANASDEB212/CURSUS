package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreateModuleRequest {

    @NotBlank(message = "Name is required")
    private String name;

    @NotBlank(message = "Code is required")
    private String code;

    @NotNull(message = "Module coefficient is required")
    @DecimalMin(value = "0.5", message = "Coefficient must be at least 0.5")
    private BigDecimal coefModule;

    @NotNull
    @DecimalMin("0.0") @DecimalMax("1.0")
    private BigDecimal coefCc;

    @DecimalMin("0.0") @DecimalMax("1.0")
    private BigDecimal coefTp;

    @NotNull
    @DecimalMin("0.0") @DecimalMax("1.0")
    private BigDecimal coefEf;

    private Boolean hasTp = false;

    @NotNull(message = "Department is required")
    private Long departmentId;

    @NotNull(message = "Semester is required")
    private Long semesterId;
}
