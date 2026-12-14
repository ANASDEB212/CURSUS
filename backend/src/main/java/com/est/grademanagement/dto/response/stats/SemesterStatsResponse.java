package com.est.grademanagement.dto.response.stats;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class SemesterStatsResponse {
    private Long semesterId;
    private String semesterName;
    private int totalStudents;
    private BigDecimal averageSemesterGrade;
    private long validated;
    private long compensated;
    private long failed;
    private double successRate;
    private List<ModuleStatsResponse> moduleStats;
}
