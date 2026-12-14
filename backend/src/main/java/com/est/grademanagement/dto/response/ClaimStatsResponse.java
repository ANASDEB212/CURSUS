package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class ClaimStatsResponse {
    private Long semesterId;
    private String semesterName;
    private long totalClaims;
    private long pending;
    private long underReview;
    private long accepted;
    private long rejected;
    private long confirmed;
    private long rejectedFinal;
    private long closed;
    private Map<String, Long> byType;
    private Map<String, Long> byModule;
}
