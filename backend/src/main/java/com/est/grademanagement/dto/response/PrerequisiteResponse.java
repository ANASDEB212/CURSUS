package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class PrerequisiteResponse {
    private Long id;
    private Long moduleId;
    private Long requiredModuleId;
    private String requiredModuleName;
    private String requiredModuleCode;
    private BigDecimal minGradeRequired;
}
