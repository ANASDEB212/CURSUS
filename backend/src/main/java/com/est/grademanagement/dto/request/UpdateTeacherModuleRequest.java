package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateTeacherModuleRequest {
    @NotNull private Long teacherId;
    @NotNull private Long oldModuleId;
    @NotNull private Long oldGroupId;
    @NotNull private Long newModuleId;
    @NotNull private Long newGroupId;
}
