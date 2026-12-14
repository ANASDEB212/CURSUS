package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class TeacherModuleResponse {
    private Long teacherId;
    private String teacherFirstName;
    private String teacherLastName;
    private Long moduleId;
    private String moduleName;
    private String moduleCode;
    private Long semesterId;
    private String semesterName;
    private Long groupId;
    private String groupName;
}
