package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateDepartmentRequest {

    @NotBlank(message = "Name is required")
    private String name;

    @NotBlank(message = "Code is required")
    private String code;

    @NotNull(message = "Le chef de filière est obligatoire")
    private Long headTeacherId;

    @NotNull(message = "Academic year is required")
    private Long academicYearId;
}
