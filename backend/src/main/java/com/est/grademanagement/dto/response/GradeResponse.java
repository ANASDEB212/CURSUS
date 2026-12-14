package com.est.grademanagement.dto.response;

import com.est.grademanagement.enums.GradeStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class GradeResponse {
    private Long id;
    private Long studentId;
    private String studentName;
    private String studentCne;
    private Long moduleId;
    private String moduleName;
    private String moduleCode;
    private BigDecimal ccGrade;
    private BigDecimal tpGrade;
    private BigDecimal efGrade;
    private BigDecimal nfNormal;
    private BigDecimal retakeGrade;
    private BigDecimal nfFinal;
    private GradeStatus status;
    private Boolean isRetakeDone;
    private Boolean hasTp;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
