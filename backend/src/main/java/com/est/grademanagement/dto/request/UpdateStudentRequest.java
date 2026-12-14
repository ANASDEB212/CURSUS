package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.time.LocalDate;

@Data
public class UpdateStudentRequest {

    @NotBlank(message = "First name is required")
    private String firstName;

    @NotBlank(message = "Last name is required")
    private String lastName;

    @Email(message = "Invalid email format")
    private String email;

    private String cin;
    @Pattern(regexp = "^(\\+[1-9]\\d{6,14})?$", message = "Format invalide — ex: +212645230750")
    private String phone;
    private LocalDate birthDate;
    private Long groupId;
}
