package com.cst438.controller;

import com.cst438.domain.*;
import com.cst438.dto.EnrollmentDTO;
import com.cst438.dto.SectionDTO;
import com.cst438.service.GradebookServiceProxy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.time.LocalDate;

@RestController
public class StudentScheduleController {

    private final EnrollmentRepository enrollmentRepository;
    private final SectionRepository sectionRepository;
    private final UserRepository userRepository;
    private final GradebookServiceProxy gradebook;

    public StudentScheduleController(
            EnrollmentRepository enrollmentRepository,
            SectionRepository sectionRepository,
            UserRepository userRepository,
            GradebookServiceProxy gradebook
    ) {
        this.enrollmentRepository = enrollmentRepository;
        this.sectionRepository = sectionRepository;
        this.userRepository = userRepository;
        this.gradebook = gradebook;
    }


    @PostMapping("/enrollments/sections/{sectionNo}")
    @PreAuthorize("hasAuthority('SCOPE_ROLE_STUDENT')")
    public EnrollmentDTO addCourse(
            @PathVariable int sectionNo,
            Principal principal ) throws Exception  {

        // create and save an EnrollmentEntity
        //  relate enrollment to the student's User entity and to the Section entity
        //  check that student is not already enrolled in the section
        //  check that the current date is not before addDate, not after addDeadline
		//  of the section's term.  Return an EnrollmentDTO with the id of the 
		//  Enrollment and other fields.

        User student = userRepository.findByEmail(principal.getName());

        if (student == null || !"STUDENT".equals(student.getType())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "invalid student");
        }

        Section section = sectionRepository.findById(sectionNo).orElse(null);

        if (section == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "section not found");
        }

        // Check for duplicate enrollment.
        if (enrollmentRepository.findEnrollmentBySectionNoAndStudentId(
                sectionNo, student.getId()) != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "student already enrolled");
        }

        // Check that enrollment is open for the term.
        Term term = section.getTerm();
        LocalDate today = LocalDate.now();

        if (today.isBefore(term.getAddDate().toLocalDate()) ||
                today.isAfter(term.getAddDeadline().toLocalDate())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "section is not open for enrollment");
        }

        // Create and save the enrollment.
        Enrollment enrollment = new Enrollment();
        enrollment.setStudent(student);
        enrollment.setSection(section);
        enrollment.setGrade(null);

        enrollmentRepository.save(enrollment);

        EnrollmentDTO result = new EnrollmentDTO(
                enrollment.getEnrollmentId(),
                enrollment.getGrade(),
                student.getId(),
                student.getName(),
                student.getEmail(),
                section.getCourse().getCourseId(),
                section.getCourse().getTitle(),
                section.getSectionId(),
                section.getSectionNo(),
                section.getBuilding(),
                section.getRoom(),
                section.getTimes(),
                section.getCourse().getCredits(),
                term.getYear(),
                term.getSemester()
        );

        // Notify Gradebook of the new enrollment.
        gradebook.sendMessage("addEnrollment", result);

        return result;
    }

    // student drops a course
    @DeleteMapping("/enrollments/{enrollmentId}")
    @PreAuthorize("hasAuthority('SCOPE_ROLE_STUDENT')")
    public void dropCourse(@PathVariable("enrollmentId") int enrollmentId, Principal principal) throws Exception {

        // check that enrollment belongs to the logged in student
		// and that today is not after the dropDeadLine for the term.

        Enrollment enrollment = enrollmentRepository
                .findById(enrollmentId).orElse(null);

        if (enrollment == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "enrollment not found");
        }

        // Verify that the enrollment belongs to the logged-in student.
        if (!enrollment.getStudent().getEmail().equals(principal.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "enrollment does not belong to student");
        }

        // Check the drop deadline.
        Term term = enrollment.getSection().getTerm();

        if (LocalDate.now().isAfter(term.getDropDeadline().toLocalDate())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "drop deadline has passed");
        }

        // Delete the enrollment and notify Gradebook.
        enrollmentRepository.delete(enrollment);
        gradebook.sendMessage("deleteEnrollment", enrollmentId);
    }
}
