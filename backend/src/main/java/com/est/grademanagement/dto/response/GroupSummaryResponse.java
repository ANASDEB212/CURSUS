package com.est.grademanagement.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class GroupSummaryResponse {
    private Long groupId;
    private String groupName;
    private int studentCount;
    private int gradeCount;
    private int deliberationCount;
    private int absenceCount;
    private int claimCount;
}
