package com.est.grademanagement.dto.response;

import com.est.grademanagement.enums.Role;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
public class ProfileResponse {
    private Long userId;
    private String username;
    private String email;
    private Role role;
    private String firstName;
    private String lastName;
    private String phone;
    private String cne;
    private LocalDate birthDate;
    private String groupName;
    private Long departmentId;
    private String departmentName;
    private String academicYearLabel;
    private String speciality;
    private String grade;
}
