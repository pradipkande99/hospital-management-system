package com.hms;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.api.ApiModels.*;
import com.hms.service.HmsService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HospitalApiTest {
    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired HmsService service;
    @Test
    void applicationServesTheFrontend() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("MediCare")));
    }

    @Test
    void patientCanRegisterAndReceiveTokenWithoutExposingPasswordHash() throws Exception {
        String email = uniqueEmail();
        RegisterRequest request = new RegisterRequest("Taylor Patient", email, "safe-password-123",
                "9876543210", null, "Other", null, null);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role", is("PATIENT")))
                .andExpect(jsonPath("$.email", is(email)))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void disabledAccountCannotReuseAnIssuedToken() throws Exception {
        AuthResponse patient = service.register(new RegisterRequest("Taylor Patient", uniqueEmail(),
                "safe-password-123", null, null, null, null, null));
        var profile = service.searchPatients(patient.email()).get(0);
        service.setPatientActive(profile.id(), false);

        mockMvc.perform(get("/api/appointments/mine")
                        .header("Authorization", "Bearer " + patient.token()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedAdminEndpointRejectsUnauthenticatedAndPatientUsers() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized());

        AuthResponse patient = service.register(new RegisterRequest("Taylor Patient", uniqueEmail(),
                "safe-password-123", null, null, null, null, null));
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + patient.token()))
                .andExpect(status().isForbidden());
    }

    @Test
    void aDoctorTimeSlotCannotBeBookedTwice() {
        String email = uniqueEmail();
        service.register(new RegisterRequest("Taylor Patient", email, "safe-password-123",
                null, null, null, null, null));
        DepartmentView department = service.listDepartments().stream().findFirst().orElseThrow();
        service.createDoctor(new DoctorRequest("Dr. Example", uniqueEmail(), "another-safe-password-123",
                department.id(), "MBBS", 4, new BigDecimal("800.00")));

        var doctor = service.listDoctors(department.id()).stream()
                .filter(item -> item.name().equals("Dr. Example")).findFirst().orElseThrow();
        LocalDate date = LocalDate.now().plusDays(1);
        AppointmentRequest booking = new AppointmentRequest(doctor.id(), date, LocalTime.of(9, 0), "Routine visit");

        service.bookAppointment(email, booking);
        org.junit.jupiter.api.Assertions.assertThrows(
                com.hms.service.ApiException.class, () -> service.bookAppointment(email, booking));
    }

    private String uniqueEmail() {
        return "patient-" + UUID.randomUUID() + "@example.test";
    }
}
