package com.est.grademanagement.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AcademicYearSummaryResponse {
    private Long academicYearId;
    private String academicYearLabel;
    private String status;
    private int groupCount;
    private int studentCount;
    private int semesterCount;
    private int moduleCount;
    private int gradeCount;
    private int deliberationCount;
    private int claimCount;
}
