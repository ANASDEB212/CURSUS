package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DepartmentResponse {
    private Long id;
    private String name;
    private String code;
    private Long headTeacherId;
    private String headTeacherName;
    private Long academicYearId;
    private String academicYearLabel;
}
