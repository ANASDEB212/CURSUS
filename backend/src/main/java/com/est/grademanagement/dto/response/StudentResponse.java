package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
public class StudentResponse {
    private Long id;
    private String cne;
    private String cin;
    private String firstName;
    private String lastName;
    private LocalDate birthDate;
    private String phone;
    private String username;
    private String email;
    private Long groupId;
    private String groupName;
    private String departmentName;
    private Long academicYearId;
    private String academicYearLabel;
    private Boolean enabled;
}
