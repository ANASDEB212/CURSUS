package com.est.grademanagement.dto.response.stats;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class DepartmentStatsResponse {
    private Long departmentId;
    private String departmentName;
    private String departmentCode;
    private int totalStudents;
    private int totalModules;
    private BigDecimal overallAverageGrade;
    private long deliberationsTotal;
    private long deliberationsValidated;
    private long deliberationsCompensated;
    private long deliberationsFailed;
    private double successRate;
    private double compensationRate;
    private double failureRate;
}
