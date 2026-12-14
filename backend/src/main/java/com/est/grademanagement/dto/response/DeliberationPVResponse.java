package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class DeliberationPVResponse {
    private Long id;
    private Long deliberationId;
    private LocalDateTime generatedAt;
    private String generatedByUsername;
    private String signatureHash;
    private String contentSnapshot;
}
