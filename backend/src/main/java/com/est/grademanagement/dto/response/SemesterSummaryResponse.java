package com.est.grademanagement.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SemesterSummaryResponse {
    private Long semesterId;
    private String semesterName;
    private int moduleCount;
    private int gradeCount;
    private int deliberationCount;
    private int claimCount;
}
