package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AssignDepartmentHeadRequest(
        @NotNull @Positive Long teacherId,
        @Positive Long currentHeadTeacherId
) {}
