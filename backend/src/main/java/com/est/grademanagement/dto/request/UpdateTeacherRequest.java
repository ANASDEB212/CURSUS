package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class UpdateTeacherRequest {

    @NotBlank(message = "First name is required")
    private String firstName;

    @NotBlank(message = "Last name is required")
    private String lastName;

    private String speciality;
    private String grade;
    @Pattern(regexp = "^(\\+[1-9]\\d{6,14})?$", message = "Format invalide — ex: +212645230750")
    private String phone;
}
