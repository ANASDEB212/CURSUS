package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDate;
import java.util.regex.Matcher;

@Data
public class CreateStudentRequest {

    private static final java.util.regex.Pattern MOROCCAN_PHONE =
            java.util.regex.Pattern.compile("(?:0|212)?([5-8]\\d{8})");

    @NotBlank(message = "Le nom d’utilisateur est obligatoire")
    @Size(max = 50, message = "Le nom d’utilisateur est limité à 50 caractères")
    private String username;

    @NotBlank(message = "L’e-mail est obligatoire")
    @Email(message = "Adresse e-mail invalide")
    @Size(max = 100, message = "L’e-mail est limité à 100 caractères")
    private String email;

    @NotBlank(message = "Le mot de passe est obligatoire")
    @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères")
    private String password;

    @NotBlank(message = "Le CNE est obligatoire")
    @Size(max = 20, message = "Le CNE est limité à 20 caractères")
    private String cne;

    @NotBlank(message = "Le CIN est obligatoire")
    @Size(max = 20, message = "Le CIN est limité à 20 caractères")
    private String cin;

    @NotBlank(message = "Le prénom est obligatoire")
    @Size(max = 50, message = "Le prénom est limité à 50 caractères")
    private String firstName;

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 50, message = "Le nom est limité à 50 caractères")
    private String lastName;

    @NotNull(message = "La date de naissance est obligatoire")
    private LocalDate birthDate;

    @NotBlank(message = "Le téléphone est obligatoire")
    @Pattern(regexp = "^\\+[1-9]\\d{6,14}$", message = "Téléphone invalide. Exemple : 0645230750 ou +212645230750")
    private String phone;

    @NotNull(message = "Le groupe est obligatoire")
    private Long groupId;

    private Long academicYearId;

    public void setPhone(String phone) {
        if (phone == null) {
            this.phone = null;
            return;
        }
        String value = phone.strip();
        if (value.startsWith("-")) {
            this.phone = value;
            return;
        }
        value = value.replaceAll("(?U)[\\s().-]", "");
        if (value.startsWith("00")) {
            this.phone = "+" + value.substring(2);
            return;
        }
        Matcher local = MOROCCAN_PHONE.matcher(value);
        this.phone = local.matches() ? "+212" + local.group(1) : value;
    }
}
