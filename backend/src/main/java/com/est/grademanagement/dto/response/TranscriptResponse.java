package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
public class TranscriptResponse {
    private Long studentId;
    private String studentCne;
    private String firstName;
    private String lastName;
    private LocalDate birthDate;
    private String groupName;
    private String departmentName;
    private String academicYearLabel;
    private BigDecimal cumulativeAverage;
    private List<SemesterTranscript> semesters;

    @Data
    @Builder
    public static class SemesterTranscript {
        private Long semesterId;
        private String semesterName;
        private int semesterNumber;
        private BigDecimal semesterAverage;
        private String result;
        private String deliberationStatus;
        private Boolean isCompensated;
        private List<GradeResponse> grades;
    }
}
