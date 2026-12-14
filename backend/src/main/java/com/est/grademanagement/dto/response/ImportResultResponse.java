package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class ImportResultResponse {
    private int totalRows;
    private int importedRows;
    private int errorRows;
    private List<String> errors;
    private List<GradeResponse> importedGrades;

    public static ImportResultResponse empty(String error) {
        return ImportResultResponse.builder()
                .totalRows(0).importedRows(0).errorRows(0)
                .errors(List.of(error)).importedGrades(List.of())
                .build();
    }
}
