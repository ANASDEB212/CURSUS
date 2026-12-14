package com.est.grademanagement.dto.request;

import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class UpdateProfileRequest {
    private String username;
    @Pattern(
        regexp = "^[\\w.+\\-]+@edu\\.uiz\\.ac\\.ma$",
        message = "L'email doit se terminer par @edu.uiz.ac.ma"
    )
    private String email;
    private String firstName;
    private String lastName;
    private String phone;
}
