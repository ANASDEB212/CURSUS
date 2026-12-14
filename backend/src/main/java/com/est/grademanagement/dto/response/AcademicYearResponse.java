package com.est.grademanagement.dto.response;

import com.est.grademanagement.enums.AcademicYearStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class AcademicYearResponse {
    private Long id;
    private String label;
    private LocalDate startDate;
    private LocalDate endDate;
    private Boolean isCurrent;
    private AcademicYearStatus status;
    private LocalDateTime createdAt;
}
