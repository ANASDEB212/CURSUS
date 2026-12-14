package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CreateSemesterRequest {
    @NotBlank
    @Size(max = 50, message = "Le nom ne doit pas dépasser 50 caractères")
    private String name;
    @NotNull
    @Min(1)
    @Max(6)
    private Integer number;
    @NotNull
    private Long academicYearId;
    private LocalDate startDate;
    private LocalDate endDate;
}
