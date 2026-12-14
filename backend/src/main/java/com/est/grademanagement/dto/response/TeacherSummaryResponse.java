package com.est.grademanagement.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TeacherSummaryResponse {
    private Long teacherId;
    private String teacherName;
    private String headOfDepartmentName;
    private int moduleCount;
    private int departmentGroupCount;
    private int departmentStudentCount;
}
