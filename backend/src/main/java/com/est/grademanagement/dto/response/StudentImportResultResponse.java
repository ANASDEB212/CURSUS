package com.est.grademanagement.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class StudentImportResultResponse {
    private int totalRows;
    private int importedRows;
    private int errorRows;
    private List<String> errors;
}
