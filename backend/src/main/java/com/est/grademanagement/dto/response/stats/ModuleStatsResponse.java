package com.est.grademanagement.dto.response.stats;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

@Data
@Builder
public class ModuleStatsResponse {
    private Long moduleId;
    private String moduleName;
    private String moduleCode;
    private int totalGrades;
    private BigDecimal averageCc;
    private BigDecimal averageTp;
    private BigDecimal averageEf;
    private BigDecimal averageNfNormal;
    private BigDecimal averageNfFinal;
    private BigDecimal minNfFinal;
    private BigDecimal maxNfFinal;
    private long validated;
    private long retake;
    private long failed;
    private double successRate;
    private double failureRate;
    private double retakeRate;
    private Map<String, Long> gradeDistribution;
}
