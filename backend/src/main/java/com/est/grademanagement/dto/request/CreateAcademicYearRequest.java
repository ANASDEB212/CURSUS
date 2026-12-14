package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CreateAcademicYearRequest {

    @NotBlank(message = "Label is required (e.g. 2024-2025)")
    private String label;

    @NotNull private LocalDate startDate;
    @NotNull private LocalDate endDate;
}
