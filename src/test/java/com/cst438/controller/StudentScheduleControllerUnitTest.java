package com.cst438.controller;

import com.cst438.domain.*;
import com.cst438.dto.*;
import com.cst438.service.GradebookServiceProxy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.sql.Date;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
public class StudentScheduleControllerUnitTest {

    @Autowired
    private WebTestClient client;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private SectionRepository sectionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TermRepository termRepository;

    @MockitoBean
    GradebookServiceProxy gradebookService;

    private User student;
    private String originalPassword;
    private Term originalTerm;

    @BeforeEach
    public void setup() {
        student = userRepository.findByEmail("sam@csumb.edu");

        originalPassword = student.getPassword();
        student.setPassword(new BCryptPasswordEncoder().encode("sam"));
        userRepository.save(student);

        originalTerm = termRepository.findById(12).orElseThrow();

        Term term = termRepository.findById(12).orElseThrow();
        term.setAddDate(Date.valueOf(LocalDate.now().minusDays(10)));
        term.setAddDeadline(Date.valueOf(LocalDate.now().plusDays(10)));
        term.setDropDeadline(Date.valueOf(LocalDate.now().plusDays(10)));
        termRepository.save(term);
    }

    @AfterEach
    public void cleanup() {
        Enrollment enrollment =
                enrollmentRepository.findEnrollmentBySectionNoAndStudentId(
                        1, student.getId());

        if (enrollment != null) {
            enrollmentRepository.delete(enrollment);
        }

        student.setPassword(originalPassword);
        userRepository.save(student);
        termRepository.save(originalTerm);
    }

    private String login(String email, String password) {
        LoginDTO response = client.get().uri("/login")
                .headers(headers -> headers.setBasicAuth(email, password))
                .accept(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isOk()
                .expectBody(LoginDTO.class)
                .returnResult().getResponseBody();

        assertNotNull(response);
        assertNotNull(response.jwt());
        return response.jwt();
    }

    private EnrollmentDTO enroll(String jwt) {
        EnrollmentDTO result = client.post()
                .uri("/enrollments/sections/1")
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isOk()
                .expectBody(EnrollmentDTO.class)
                .returnResult().getResponseBody();

        assertNotNull(result);
        return result;
    }

    @Test
    public void addAndDropCourse() {
        String jwt = login("sam@csumb.edu", "sam");

        EnrollmentDTO result = enroll(jwt);

        assertTrue(result.enrollmentId() > 0);
        assertEquals("sam@csumb.edu", result.email());
        assertEquals("cst489", result.courseId());
        assertNull(result.grade());

        assertTrue(enrollmentRepository
                .findById(result.enrollmentId()).isPresent());

        verify(gradebookService, times(1))
                .sendMessage(eq("addEnrollment"), eq(result));

        client.delete()
                .uri("/enrollments/" + result.enrollmentId())
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isOk();

        assertFalse(enrollmentRepository
                .findById(result.enrollmentId()).isPresent());

        verify(gradebookService, times(1))
                .sendMessage("deleteEnrollment", result.enrollmentId());
    }

    @Test
    public void duplicateEnrollment() {
        String jwt = login("sam@csumb.edu", "sam");

        enroll(jwt);

        client.post().uri("/enrollments/sections/1")
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isBadRequest();

        verify(gradebookService, times(1))
                .sendMessage(eq("addEnrollment"), any());
    }

    @Test
    public void invalidSection() {
        String jwt = login("sam@csumb.edu", "sam");

        client.post().uri("/enrollments/sections/99999")
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isBadRequest();

        verify(gradebookService, never())
                .sendMessage(any(), any());
    }

    @Test
    public void enrollmentDeadlinePassed() {
        String jwt = login("sam@csumb.edu", "sam");

        Term term = termRepository.findById(12).orElseThrow();
        term.setAddDeadline(
                Date.valueOf(LocalDate.now().minusDays(1)));
        termRepository.save(term);

        client.post().uri("/enrollments/sections/1")
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isBadRequest();

        verify(gradebookService, never())
                .sendMessage(any(), any());
    }

    @Test
    public void dropDeadlinePassed() {
        String jwt = login("sam@csumb.edu", "sam");

        EnrollmentDTO result = enroll(jwt);

        Term term = termRepository.findById(12).orElseThrow();
        term.setDropDeadline(
                Date.valueOf(LocalDate.now().minusDays(1)));
        termRepository.save(term);

        client.delete()
                .uri("/enrollments/" + result.enrollmentId())
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isBadRequest();

        assertTrue(enrollmentRepository
                .findById(result.enrollmentId()).isPresent());

        verify(gradebookService, never())
                .sendMessage(eq("deleteEnrollment"), any());
    }

    @Test
    public void unauthorizedEnrollment() {
        String jwt = login("admin@csumb.edu", "admin");

        client.post().uri("/enrollments/sections/1")
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isForbidden();

        verify(gradebookService, never())
                .sendMessage(any(), any());
    }

    @Test
    public void invalidEnrollmentDrop() {
        String jwt = login("sam@csumb.edu", "sam");

        client.delete().uri("/enrollments/99999")
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isBadRequest();

        verify(gradebookService, never())
                .sendMessage(any(), any());
    }
}
