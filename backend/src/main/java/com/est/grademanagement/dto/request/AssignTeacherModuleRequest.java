package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignTeacherModuleRequest {
    @NotNull
    private Long teacherId;
    @NotNull
    private Long moduleId;
    @NotNull
    private Long groupId;
}
