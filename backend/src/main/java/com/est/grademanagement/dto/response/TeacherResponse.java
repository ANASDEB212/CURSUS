package com.est.grademanagement.dto.response;

import com.est.grademanagement.enums.Role;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class TeacherResponse {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String speciality;
    private String grade;
    private String phone;
    private String username;
    private Boolean enabled;
    private Role role;
}
