package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class SemesterDeliberationSummary {
    private Long semesterId;
    private String semesterName;
    private int totalStudents;
    private int validated;
    private int compensated;
    private int failed;
    private List<DeliberationResponse> deliberations;
}
