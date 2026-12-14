package com.est.grademanagement.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DepartmentSummaryResponse {
    private Long departmentId;
    private String departmentName;
    private int groupCount;
    private int studentCount;
}
