package com.hms.api;

import com.hms.api.ApiModels.*;
import com.hms.domain.PaymentStatus;
import com.hms.domain.Role;
import com.hms.service.HmsService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final HmsService service;

    public ApiController(HmsService service) {
        this.service = service;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return service.register(request);
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @GetMapping("/departments")
    public List<DepartmentView> departments() {
        return service.listDepartments();
    }

    @GetMapping("/doctors")
    public List<DoctorView> doctors(@RequestParam(required = false) Long departmentId) {
        return service.listDoctors(departmentId);
    }

    @GetMapping("/admin/doctors")
    @PreAuthorize("hasRole('ADMIN')")
    public List<DoctorView> allDoctors() {
        return service.listAllDoctors();
    }

    @GetMapping("/doctors/{id}/slots")
    public List<LocalTime> slots(@PathVariable Long id, @RequestParam LocalDate date) {
        return service.availableSlots(id, date);
    }

    @PostMapping("/appointments")
    @PreAuthorize("hasRole('PATIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentView book(@Valid @RequestBody AppointmentRequest request, Principal principal) {
        return service.bookAppointment(principal.getName(), request);
    }

    @GetMapping("/appointments/mine")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public List<AppointmentView> mine(Principal principal) {
        Role role = org.springframework.security.core.context.SecurityContextHolder.getContext()
                .getAuthentication().getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_DOCTOR")) ? Role.DOCTOR : Role.PATIENT;
        return service.appointmentsFor(principal.getName(), role);
    }

    @GetMapping("/admin/appointments")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AppointmentView> allAppointments() {
        return service.appointmentsFor("", Role.ADMIN);
    }

    @PatchMapping("/appointments/{id}/status")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR', 'ADMIN')")
    public AppointmentView updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request,
                                        Principal principal) {
        Role role = org.springframework.security.core.context.SecurityContextHolder.getContext()
                .getAuthentication().getAuthorities().stream()
                .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                .map(value -> Role.valueOf(value.substring("ROLE_".length())))
                .findFirst().orElseThrow();
        return service.updateAppointmentStatus(id, principal.getName(), role, request.status());
    }

    @PostMapping("/appointments/{id}/prescription")
    @PreAuthorize("hasRole('DOCTOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public PrescriptionView prescribe(@PathVariable Long id, @Valid @RequestBody PrescriptionRequest request,
                                      Principal principal) {
        return service.createPrescription(id, principal.getName(), request);
    }

    @GetMapping("/prescriptions/mine")
    @PreAuthorize("hasRole('PATIENT')")
    public List<PrescriptionView> prescriptions(Principal principal) {
        return service.patientPrescriptions(principal.getName());
    }

    @GetMapping("/bills/mine")
    @PreAuthorize("hasRole('PATIENT')")
    public List<BillView> bills(Principal principal) {
        return service.patientBills(principal.getName());
    }

    @GetMapping("/admin/patients")
    @PreAuthorize("hasRole('ADMIN')")
    public List<PatientView> patients(@RequestParam(required = false) String q) {
        return service.searchPatients(q);
    }

    @PostMapping("/admin/patients")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public PatientView createPatient(@Valid @RequestBody RegisterRequest request) {
        return service.createPatient(request);
    }

    @PutMapping("/admin/patients/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public PatientView updatePatient(@PathVariable Long id, @Valid @RequestBody PatientUpdateRequest request) {
        return service.updatePatient(id, request);
    }

    @PatchMapping("/admin/patients/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public PatientView updatePatientStatus(@PathVariable Long id, @Valid @RequestBody ActiveRequest request) {
        return service.setPatientActive(id, request.active());
    }

    @PutMapping("/patients/me")
    @PreAuthorize("hasRole('PATIENT')")
    public PatientView updateMyProfile(Principal principal, @Valid @RequestBody PatientUpdateRequest request) {
        return service.updatePatientProfile(principal.getName(), request);
    }

    @GetMapping("/patients/me")
    @PreAuthorize("hasRole('PATIENT')")
    public PatientView myProfile(Principal principal) {
        return service.patientProfile(principal.getName());
    }

    @PostMapping("/admin/departments")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentView createDepartment(@Valid @RequestBody DepartmentRequest request) {
        return service.createDepartment(request);
    }

    @PostMapping("/admin/doctors")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public DoctorView createDoctor(@Valid @RequestBody DoctorRequest request) {
        return service.createDoctor(request);
    }

    @PutMapping("/admin/doctors/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public DoctorView updateDoctor(@PathVariable Long id, @Valid @RequestBody DoctorUpdateRequest request) {
        return service.updateDoctor(id, request);
    }

    @PatchMapping("/admin/doctors/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public DoctorView updateDoctorStatus(@PathVariable Long id, @Valid @RequestBody ActiveRequest request) {
        return service.setDoctorActive(id, request.active());
    }

    @PostMapping("/admin/appointments/{id}/bill")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public BillView createBill(@PathVariable Long id, @Valid @RequestBody BillRequest request) {
        return service.createBill(id, request);
    }

    @PutMapping("/admin/bills/{id}/payment")
    @PreAuthorize("hasRole('ADMIN')")
    public BillView updatePayment(@PathVariable Long id, @Valid @RequestBody PaymentRequest request) {
        return service.updatePaymentStatus(id, request.status());
    }

    @GetMapping("/admin/bills")
    @PreAuthorize("hasRole('ADMIN')")
    public List<BillView> allBills() {
        return service.allBills();
    }

    @GetMapping("/admin/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    public DashboardView dashboard() {
        return service.dashboard();
    }
}
