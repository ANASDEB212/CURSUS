package com.est.grademanagement.service;

import com.est.grademanagement.dto.request.CreateSemesterRequest;
import com.est.grademanagement.entity.AcademicYear;
import com.est.grademanagement.entity.Semester;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.repository.AcademicYearRepository;
import com.est.grademanagement.repository.SemesterRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SemesterServiceTest {
    @Mock private SemesterRepository semesters;
    @Mock private AcademicYearRepository years;
    @InjectMocks private SemesterService service;

    @Test
    void rejectsDuplicateNumberInYearEvenWithDifferentNameButAllowsOtherYear() {
        when(years.findById(1L)).thenReturn(Optional.of(year(1L, "2040-2041")));
        when(years.findById(2L)).thenReturn(Optional.of(year(2L, "2041-2042")));
        when(semesters.existsByAcademicYearIdAndNumber(1L, 1)).thenReturn(true);

        var conflict = assertThrows(BusinessException.class,
                () -> service.create(request(1L, 1, "Un autre libellé")));
        assertEquals(HttpStatus.CONFLICT, conflict.getStatus());
        verify(semesters, never()).save(any());

        when(semesters.save(any(Semester.class))).thenAnswer(call -> call.getArgument(0));
        var created = service.create(request(2L, 1, "Un autre libellé"));
        assertEquals(2L, created.getAcademicYearId());
        assertEquals(1, created.getNumber());
    }

    @Test
    void allowsRenamingWhileRejectingRenumberingToAnExistingSemester() {
        var semester = Semester.builder().id(5L).academicYear(year(1L, "2040-2041"))
                .name("Semestre 1").number(1).build();
        when(semesters.findById(5L)).thenReturn(Optional.of(semester));
        when(semesters.save(semester)).thenReturn(semester);
        when(semesters.existsByAcademicYearIdAndNumber(1L, 2)).thenReturn(true);

        assertEquals("Nouveau libellé", service.update(5L, request(1L, 1, "Nouveau libellé")).getName());
        assertThrows(BusinessException.class, () -> service.update(5L, request(1L, 2, "Semestre 2")));
        assertEquals(1, semester.getNumber());
    }

    private AcademicYear year(long id, String label) {
        return AcademicYear.builder().id(id).label(label).build();
    }

    private CreateSemesterRequest request(long yearId, int number, String name) {
        var request = new CreateSemesterRequest();
        request.setAcademicYearId(yearId);
        request.setNumber(number);
        request.setName(name);
        return request;
    }
}
