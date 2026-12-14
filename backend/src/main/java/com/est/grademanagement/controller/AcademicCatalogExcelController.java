package com.est.grademanagement.controller;

import com.est.grademanagement.dto.response.StudentImportResultResponse;
import com.est.grademanagement.service.AcademicCatalogExcelService;
import com.est.grademanagement.service.AcademicCatalogExcelService.Catalog;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/{catalog:academic-years|departments|groups|modules|semesters}")
@PreAuthorize("hasRole('ROLE_ADMIN')")
@RequiredArgsConstructor
public class AcademicCatalogExcelController {
    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final AcademicCatalogExcelService excel;

    @GetMapping("/import/template")
    public ResponseEntity<byte[]> template(@PathVariable String catalog) {
        return download(catalog + "-import-template.xlsx", excel.workbook(Catalog.fromPath(catalog), true));
    }

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> export(@PathVariable String catalog) {
        return download(catalog + "-export.xlsx", excel.workbook(Catalog.fromPath(catalog), false));
    }

    @PostMapping(value = "/import/excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StudentImportResultResponse importExcel(@PathVariable String catalog, @RequestParam("file") MultipartFile file) {
        return excel.importRows(Catalog.fromPath(catalog), file);
    }

    private ResponseEntity<byte[]> download(String name, byte[] contents) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(XLSX)
                .body(contents);
    }
}
