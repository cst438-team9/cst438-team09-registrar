package com.cst438.controller;

import com.cst438.domain.*;
import com.cst438.dto.*;
import com.cst438.service.GradebookServiceProxy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.any;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
public class StudentControllerUnitTest {

    @Autowired
    private WebTestClient client;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SectionRepository sectionRepository;

    @MockitoBean
    GradebookServiceProxy gradebookService;

    @BeforeEach
    public void setupStudentPassword() {
        User student = userRepository.findByEmail("sam@csumb.edu");
        student.setPassword(new BCryptPasswordEncoder().encode("sam"));
        userRepository.save(student);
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

    @Test
    public void getScheduleAndTranscript() {
        String jwt = login("sam@csumb.edu", "sam");

        User student = userRepository.findByEmail("sam@csumb.edu");
        Section section = sectionRepository.findById(1).orElseThrow();

        Enrollment enrollment = new Enrollment();
        enrollment.setStudent(student);
        enrollment.setSection(section);
        enrollment.setGrade("A");
        enrollment = enrollmentRepository.save(enrollment);

        try {
            // Retrieve student schedule.
            client.get()
                    .uri("/enrollments?year=2026&semester=Fall")
                    .headers(headers -> headers.setBearerAuth(jwt))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(1)
                    .jsonPath("$[0].enrollmentId")
                    .isEqualTo(enrollment.getEnrollmentId())
                    .jsonPath("$[0].studentId").isEqualTo(student.getId())
                    .jsonPath("$[0].courseId").isEqualTo("cst489")
                    .jsonPath("$[0].title").isEqualTo("Software Engineering")
                    .jsonPath("$[0].year").isEqualTo(2026)
                    .jsonPath("$[0].semester").isEqualTo("Fall");

            // Retrieve student transcript.
            client.get().uri("/transcripts")
                    .headers(headers -> headers.setBearerAuth(jwt))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(1)
                    .jsonPath("$[0].courseId").isEqualTo("cst489")
                    .jsonPath("$[0].grade").isEqualTo("A")
                    .jsonPath("$[0].email").isEqualTo("sam@csumb.edu")
                    .jsonPath("$[0].credits").isEqualTo(4);

            // A different term should return an empty schedule.
            client.get()
                    .uri("/enrollments?year=2025&semester=Fall")
                    .headers(headers -> headers.setBearerAuth(jwt))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(0);

            verify(gradebookService, never()).sendMessage(any(), any());

        } finally {
            enrollmentRepository.deleteById(enrollment.getEnrollmentId());
        }
    }

    @Test
    public void missingScheduleParameter() {
        String jwt = login("sam@csumb.edu", "sam");

        client.get().uri("/enrollments?year=2026")
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isBadRequest();

        verify(gradebookService, never()).sendMessage(any(), any());
    }

    @Test
    public void unauthorizedStudentEndpoints() {
        String jwt = login("admin@csumb.edu", "admin");

        client.get()
                .uri("/enrollments?year=2026&semester=Fall")
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isForbidden();

        client.get().uri("/transcripts")
                .headers(headers -> headers.setBearerAuth(jwt))
                .exchange()
                .expectStatus().isForbidden();

        verify(gradebookService, never()).sendMessage(any(), any());
    }
}
