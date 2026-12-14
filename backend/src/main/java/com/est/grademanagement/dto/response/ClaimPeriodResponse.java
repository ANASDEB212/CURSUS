package com.est.grademanagement.dto.response;

import com.est.grademanagement.enums.GradePeriodType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ClaimPeriodResponse {
    private Long id;
    private Long semesterId;
    private String semesterName;
    private GradePeriodType type;
    private LocalDateTime openDate;
    private LocalDateTime closeDate;
    private Boolean isActive;
    private LocalDateTime createdAt;
}
