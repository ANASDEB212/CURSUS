package com.est.grademanagement.dto.response;

import com.est.grademanagement.enums.DeliberationResult;
import com.est.grademanagement.enums.DeliberationStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class DeliberationResponse {
    private Long id;
    private Long studentId;
    private String studentName;
    private String studentCne;
    private Long semesterId;
    private String semesterName;
    private BigDecimal semesterAverage;
    private Boolean isCompensated;
    private DeliberationResult result;
    private DeliberationStatus status;
    private LocalDate deliberationDate;
    private Long validatedById;
    private String validatedByUsername;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<GradeResponse> grades;
}
