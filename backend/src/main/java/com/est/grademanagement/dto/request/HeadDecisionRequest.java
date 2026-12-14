package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class HeadDecisionRequest {

    @NotNull(message = "Decision is required (CONFIRMED or REJECTED_FINAL)")
    private String decision;

    private String comment;
}
