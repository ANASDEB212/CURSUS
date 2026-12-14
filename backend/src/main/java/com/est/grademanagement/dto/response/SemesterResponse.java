package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class SemesterResponse {
    private Long id;
    private String name;
    private Integer number;
    private Long academicYearId;
    private String academicYearLabel;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDateTime createdAt;
}
