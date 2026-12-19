package com.hms.api;

import com.hms.domain.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public final class ApiModels {
    private ApiModels() {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 120) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @Size(max = 15) String phone,
            LocalDate dob,
            @Size(max = 10) String gender,
            @Size(max = 5) String bloodGroup,
            @Size(max = 255) String address) {}

    public record DepartmentRequest(@NotBlank @Size(max = 80) String name,
                                    @Size(max = 255) String description) {}

    public record PatientUpdateRequest(@NotBlank @Size(max = 100) String name, LocalDate dob,
                                       @Size(max = 10) String gender, @Size(max = 5) String bloodGroup,
                                       @Size(max = 15) String phone, @Size(max = 255) String address) {}

    public record DoctorUpdateRequest(@NotBlank @Size(max = 100) String name,
                                      @NotNull Long departmentId, @Size(max = 100) String qualification,
                                      @Min(0) @Max(70) int experienceYears,
                                      @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal consultationFee) {}

    public record ActiveRequest(@NotNull Boolean active) {}

    public record DoctorRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 120) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotNull Long departmentId,
            @Size(max = 100) String qualification,
            @Min(0) @Max(70) int experienceYears,
            @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal consultationFee) {}

    public record AppointmentRequest(@NotNull @Positive Long doctorId,
                                     @NotNull @FutureOrPresent LocalDate date,
                                     @NotNull LocalTime timeSlot,
                                     @Size(max = 255) String reason) {}

    public record StatusRequest(@NotNull AppointmentStatus status) {}

    public record PrescriptionRequest(@NotBlank @Size(max = 255) String diagnosis,
                                      @NotBlank @Size(max = 4000) String medicines,
                                      @Size(max = 500) String notes) {}

    public record BillRequest(@NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal otherCharges,
                              @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal taxPercent) {}
    public record PaymentRequest(@NotNull PaymentStatus status) {}

    public record AuthResponse(String token, Role role, String name, String email) {}
    public record MessageResponse(String message) {}
    public record DepartmentView(Long id, String name, String description) {}
    public record DoctorView(Long id, String name, String email, String department,
                             Long departmentId, String qualification, int experienceYears,
                             BigDecimal consultationFee, boolean active) {}
    public record PatientView(Long id, String name, String email, String phone, LocalDate dob,
                              String gender, String bloodGroup, String address, boolean active) {}
    public record AppointmentView(Long id, String patient, String patientEmail, String doctor,
                                 String department, LocalDate date, LocalTime timeSlot,
                                 AppointmentStatus status, String reason) {}
    public record PrescriptionView(Long id, Long appointmentId, String doctor, String patient,
                                   LocalDate appointmentDate, String diagnosis, String medicines,
                                   String notes, java.time.Instant createdAt) {}
    public record BillView(Long id, Long appointmentId, String patient, String doctor,
                           BigDecimal consultationFee, BigDecimal otherCharges, BigDecimal tax,
                           BigDecimal totalAmount, PaymentStatus paymentStatus, LocalDate billDate) {}
    public record DashboardView(long patients, long doctors, long appointmentsToday,
                                BigDecimal monthlyRevenue, long pendingAppointments,
                                long completedAppointments) {}
}
