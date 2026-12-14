package com.est.grademanagement.service;

import com.est.grademanagement.entity.Deliberation;
import com.est.grademanagement.entity.Grade;
import com.est.grademanagement.entity.Module;
import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.entity.Student;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.DeliberationStatus;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.repository.*;
import com.est.grademanagement.util.PdfGenerator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TranscriptPublicationTest {
    @Test
    void studentCannotReadOrDownloadTranscriptBeforePublication() {
        var students = mock(StudentRepository.class);
        var semesters = mock(SemesterRepository.class);
        var grades = mock(GradeRepository.class);
        var deliberations = mock(DeliberationRepository.class);
        var pdf = mock(PdfGenerator.class);
        var access = mock(AcademicResultAccess.class);
        var service = new TranscriptService(students, semesters, grades, deliberations, pdf, access);

        var actor = User.builder().id(10L).role(Role.ROLE_STUDENT).build();
        var semester = Semester.builder().id(1L).number(1).build();
        var module = Module.builder().id(1L).semester(semester).coefModule(BigDecimal.ONE).build();
        var record = Grade.builder().module(module).nfFinal(BigDecimal.TEN).build();
        when(access.currentUser()).thenReturn(actor);
        when(students.findById(2L)).thenReturn(Optional.of(Student.builder().id(2L).user(actor).build()));
        when(semesters.findById(1L)).thenReturn(Optional.of(semester));
        when(grades.findByStudentId(2L)).thenReturn(List.of(record));
        assertTrue(service.getTranscript(2L).getSemesters().isEmpty());
        assertThrows(BusinessException.class, () -> service.generateTranscriptPdf(2L));
        assertThrows(BusinessException.class, () -> service.generateTranscriptPdfForSemester(2L, 1L));
        verifyNoInteractions(pdf);

        semester.setResultsPublishedAt(LocalDateTime.now());
        when(deliberations.findByStudentIdAndSemesterId(2L, 1L)).thenReturn(Optional.of(
                Deliberation.builder().status(DeliberationStatus.LOCKED).build()));
        assertEquals(1, service.getTranscript(2L).getSemesters().size());
        when(pdf.generateTranscript(any())).thenReturn(new byte[]{42});
        assertArrayEquals(new byte[]{42}, service.generateTranscriptPdfForSemester(2L, 1L));
    }
}
