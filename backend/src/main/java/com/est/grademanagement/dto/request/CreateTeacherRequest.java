package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class CreateTeacherRequest {

    @NotBlank(message = "Username is required")
    @Size(min = 3, message = "Username doit contenir au moins 3 caractères")
    private String username;

    @NotBlank(message = "Email is required")
    @Pattern(
        regexp = "^[\\w.+\\-]+@edu\\.uiz\\.ac\\.ma$",
        message = "L'email doit se terminer par @edu.uiz.ac.ma"
    )
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Minimum 8 caractères")
    @Pattern(
        regexp = "^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).+$",
        message = "Le mot de passe doit contenir une majuscule, un chiffre et un caractère spécial"
    )
    private String password;

    @NotBlank(message = "First name is required")
    private String firstName;

    @NotBlank(message = "Last name is required")
    private String lastName;

    private String speciality;
    private String grade;
    @Pattern(regexp = "^(\\+[1-9]\\d{6,14})?$", message = "Format invalide — ex: +212645230750")
    private String phone;
}
