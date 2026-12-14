package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class ModuleResponse {
    private Long id;
    private String name;
    private String code;
    private BigDecimal coefModule;
    private BigDecimal coefCc;
    private BigDecimal coefTp;
    private BigDecimal coefEf;
    private Boolean hasTp;
    private Long departmentId;
    private String departmentName;
    private Long semesterId;
    private String semesterName;
}
