package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class GroupResponse {
    private Long id;
    private String name;
    private Long departmentId;
    private String departmentName;
    private Long academicYearId;
    private String academicYearLabel;
    private LocalDateTime createdAt;
}
