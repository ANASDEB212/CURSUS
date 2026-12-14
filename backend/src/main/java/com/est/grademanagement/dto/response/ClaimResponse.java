package com.est.grademanagement.dto.response;

import com.est.grademanagement.enums.ClaimStatus;
import com.est.grademanagement.enums.ClaimType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class ClaimResponse {
    private Long id;
    private Long studentId;
    private String studentName;
    private String studentCne;
    private Long gradeId;
    private Long moduleId;
    private String moduleName;
    private Long semesterId;
    private String semesterName;
    private ClaimType type;
    private String description;
    private BigDecimal requestedGrade;
    private String teacherComment;
    private String teacherDecision;
    private LocalDateTime teacherReviewedAt;
    private String headComment;
    private String headDecision;
    private LocalDateTime headReviewedAt;
    private BigDecimal oldGrade;
    private BigDecimal newGrade;
    private LocalDateTime correctionAppliedAt;
    private ClaimStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
