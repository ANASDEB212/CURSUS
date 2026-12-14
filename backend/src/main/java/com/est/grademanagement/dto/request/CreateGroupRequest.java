package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateGroupRequest {
    @NotBlank
    private String name;
    @NotNull
    private Long departmentId;
    @NotNull
    private Long academicYearId;
}
