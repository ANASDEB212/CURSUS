package com.est.grademanagement.dto.response;

import com.est.grademanagement.enums.DeliberationResult;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class RankingEntry {
    private int rank;
    private Long studentId;
    private String studentName;
    private String studentCne;
    private String groupName;
    private BigDecimal semesterAverage;
    private DeliberationResult result;
    private Boolean isCompensated;
}
