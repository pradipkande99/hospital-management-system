package com.hms.service;

import com.hms.api.ApiModels.*;
import com.hms.domain.*;
import com.hms.repository.*;
import com.hms.security.JwtService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HmsService {
    private static final List<LocalTime> DAILY_SLOTS = List.of(
            LocalTime.of(9, 0), LocalTime.of(9, 30), LocalTime.of(10, 0), LocalTime.of(10, 30),
            LocalTime.of(11, 0), LocalTime.of(11, 30), LocalTime.of(12, 0), LocalTime.of(12, 30),
            LocalTime.of(14, 0), LocalTime.of(14, 30), LocalTime.of(15, 0), LocalTime.of(15, 30),
            LocalTime.of(16, 0), LocalTime.of(16, 30));

    private final UserRepository users;
    private final PatientRepository patients;
    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;
    private final PrescriptionRepository prescriptions;
    private final BillRepository bills;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public HmsService(UserRepository users, PatientRepository patients, DepartmentRepository departments,
                      DoctorRepository doctors, AppointmentRepository appointments,
                      PrescriptionRepository prescriptions, BillRepository bills,
                      PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.patients = patients;
        this.departments = departments;
        this.doctors = doctors;
        this.appointments = appointments;
        this.prescriptions = prescriptions;
        this.bills = bills;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        UserAccount user = users.save(new UserAccount(email, passwordEncoder.encode(request.password()),
                Role.PATIENT, request.name().trim()));
        patients.save(new Patient(user, request.dob(), trimToNull(request.gender()),
                trimToNull(request.bloodGroup()), trimToNull(request.phone()), trimToNull(request.address())));
        return authResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        UserAccount user = users.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return authResponse(user);
    }

    @Transactional(readOnly = true)
    public List<DepartmentView> listDepartments() {
        return departments.findAll().stream()
                .sorted((a, b) -> a.getName().compareToIgnoreCase(b.getName()))
                .map(d -> new DepartmentView(d.getId(), d.getName(), d.getDescription())).toList();
    }

    @Transactional(readOnly = true)
    public List<DoctorView> listDoctors(Long departmentId) {
        List<Doctor> result = departmentId == null
                ? doctors.findAllByUser_ActiveTrueOrderByNameAsc()
                : doctors.findByDepartment_IdAndUser_ActiveTrueOrderByNameAsc(departmentId);
        return result.stream().map(this::doctorView).toList();
    }

    @Transactional(readOnly = true)
    public List<DoctorView> listAllDoctors() {
        return doctors.findAllByOrderByNameAsc().stream().map(this::doctorView).toList();
    }

    @Transactional(readOnly = true)
    public List<LocalTime> availableSlots(Long doctorId, LocalDate date) {
        if (date == null || date.isBefore(LocalDate.now())) {
            throw ApiException.badRequest("Choose today or a future date");
        }
        requireDoctor(doctorId);
        return DAILY_SLOTS.stream()
                .filter(slot -> !date.equals(LocalDate.now()) || slot.isAfter(LocalTime.now()))
                .filter(slot -> !appointments.existsByDoctor_IdAndAppointmentDateAndTimeSlotAndStatusNot(
                        doctorId, date, slot, AppointmentStatus.CANCELLED))
                .toList();
    }

    @Transactional
    public AppointmentView bookAppointment(String email, AppointmentRequest request) {
        if (!DAILY_SLOTS.contains(request.timeSlot())) {
            throw ApiException.badRequest("Choose a valid clinic time slot");
        }
        if (request.date().isBefore(LocalDate.now())
                || (request.date().equals(LocalDate.now()) && !request.timeSlot().isAfter(LocalTime.now()))) {
            throw ApiException.badRequest("Appointments must be booked for a future time");
        }
        Doctor doctor = doctors.findLockedById(request.doctorId())
                .orElseThrow(() -> ApiException.notFound("Doctor not found"));
        if (!doctor.getUser().isActive()) {
            throw ApiException.notFound("Doctor not found");
        }
        if (appointments.existsByDoctor_IdAndAppointmentDateAndTimeSlotAndStatusNot(
                doctor.getId(), request.date(), request.timeSlot(), AppointmentStatus.CANCELLED)) {
            throw ApiException.conflict("Selected time slot is no longer available");
        }
        Patient patient = patients.findByUser_EmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Patient profile not found"));
        Appointment appointment = appointments.save(new Appointment(patient, doctor,
                request.date(), request.timeSlot(), trimToNull(request.reason())));
        return appointmentView(appointment);
    }

    @Transactional(readOnly = true)
    public List<AppointmentView> appointmentsFor(String email, Role role) {
        List<Appointment> list = switch (role) {
            case PATIENT -> appointments.findByPatient_User_EmailIgnoreCaseOrderByAppointmentDateDescTimeSlotAsc(email);
            case DOCTOR -> appointments.findByDoctor_User_EmailIgnoreCaseOrderByAppointmentDateAscTimeSlotAsc(email);
            case ADMIN -> appointments.findAllByOrderByAppointmentDateDescTimeSlotDesc();
        };
        return list.stream().map(this::appointmentView).toList();
    }

    @Transactional
    public AppointmentView updateAppointmentStatus(Long id, String email, Role role, AppointmentStatus status) {
        Appointment appointment = requireAppointment(id);
        if (role == Role.PATIENT) {
            if (!appointment.getPatient().getUser().getEmail().equalsIgnoreCase(email)
                    || status != AppointmentStatus.CANCELLED
                    || appointment.getAppointmentDate().isBefore(LocalDate.now())
                    || (appointment.getAppointmentDate().equals(LocalDate.now())
                    && !appointment.getTimeSlot().isAfter(LocalTime.now()))) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Patients may only cancel their own upcoming appointments");
            }
        } else if (role == Role.DOCTOR) {
            if (!appointment.getDoctor().getUser().getEmail().equalsIgnoreCase(email)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "You may only update your own appointments");
            }
            boolean validTransition = (appointment.getStatus() == AppointmentStatus.PENDING
                    && (status == AppointmentStatus.CONFIRMED || status == AppointmentStatus.CANCELLED))
                    || (appointment.getStatus() == AppointmentStatus.CONFIRMED
                    && (status == AppointmentStatus.COMPLETED || status == AppointmentStatus.CANCELLED));
            if (!validTransition) {
                throw ApiException.badRequest("This appointment status transition is not allowed");
            }
        }
        appointment.setStatus(status);
        return appointmentView(appointment);
    }

    @Transactional
    public PrescriptionView createPrescription(Long appointmentId, String email, PrescriptionRequest request) {
        Appointment appointment = requireAppointment(appointmentId);
        if (!appointment.getDoctor().getUser().getEmail().equalsIgnoreCase(email)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You may only prescribe for your own appointments");
        }
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw ApiException.badRequest("A cancelled appointment cannot receive a prescription");
        }
        if (prescriptions.findByAppointment_Id(appointmentId).isPresent()) {
            throw ApiException.conflict("A prescription already exists for this appointment");
        }
        Prescription prescription = prescriptions.save(new Prescription(appointment,
                request.diagnosis().trim(), request.medicines().trim(), trimToNull(request.notes())));
        return prescriptionView(prescription);
    }

    @Transactional(readOnly = true)
    public List<PrescriptionView> patientPrescriptions(String email) {
        return prescriptions.findByAppointment_Patient_User_EmailIgnoreCaseOrderByCreatedAtDesc(email)
                .stream().map(this::prescriptionView).toList();
    }

    @Transactional
    public BillView createBill(Long appointmentId, BillRequest request) {
        Appointment appointment = requireAppointment(appointmentId);
        if (bills.existsByAppointment_Id(appointmentId)) {
            throw ApiException.conflict("A bill already exists for this appointment");
        }
        BigDecimal fee = appointment.getDoctor().getConsultationFee();
        BigDecimal other = request.otherCharges().setScale(2, RoundingMode.HALF_UP);
        BigDecimal subtotal = fee.add(other);
        BigDecimal tax = subtotal.multiply(request.taxPercent()).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        Bill bill = bills.save(new Bill(appointment, fee, other, tax, subtotal.add(tax)));
        return billView(bill);
    }

    @Transactional
    public BillView updatePaymentStatus(Long billId, PaymentStatus status) {
        Bill bill = bills.findById(billId).orElseThrow(() -> ApiException.notFound("Bill not found"));
        bill.setPaymentStatus(status);
        return billView(bill);
    }

    @Transactional(readOnly = true)
    public List<BillView> patientBills(String email) {
        return bills.findByAppointment_Patient_User_EmailIgnoreCaseOrderByBillDateDesc(email)
                .stream().map(this::billView).toList();
    }

    @Transactional(readOnly = true)
    public List<BillView> allBills() {
        return bills.findAllByOrderByBillDateDesc().stream().map(this::billView).toList();
    }

    @Transactional(readOnly = true)
    public List<PatientView> searchPatients(String query) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return patients.findAll().stream()
                .filter(p -> normalized.isEmpty()
                        || p.getUser().getName().toLowerCase(Locale.ROOT).contains(normalized)
                        || p.getUser().getEmail().toLowerCase(Locale.ROOT).contains(normalized)
                        || (p.getPhone() != null && p.getPhone().contains(normalized)))
                .map(this::patientView)
                .toList();
    }

    @Transactional
    public PatientView createPatient(RegisterRequest request) {
        register(request);
        return patients.findByUser_EmailIgnoreCase(normalizeEmail(request.email()))
                .map(this::patientView).orElseThrow(() -> ApiException.notFound("Patient profile not found"));
    }

    @Transactional
    public PatientView updatePatient(Long id, PatientUpdateRequest request) {
        Patient patient = patients.findById(id).orElseThrow(() -> ApiException.notFound("Patient not found"));
        patient.getUser().setName(request.name().trim());
        patient.setDob(request.dob());
        patient.setGender(trimToNull(request.gender()));
        patient.setBloodGroup(trimToNull(request.bloodGroup()));
        patient.setPhone(trimToNull(request.phone()));
        patient.setAddress(trimToNull(request.address()));
        return patientView(patient);
    }

    @Transactional
    public PatientView updatePatientProfile(String email, PatientUpdateRequest request) {
        Patient patient = patients.findByUser_EmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Patient profile not found"));
        return updatePatient(patient.getId(), request);
    }

    @Transactional(readOnly = true)
    public PatientView patientProfile(String email) {
        return patients.findByUser_EmailIgnoreCase(email).map(this::patientView)
                .orElseThrow(() -> ApiException.notFound("Patient profile not found"));
    }

    @Transactional
    public PatientView setPatientActive(Long id, boolean active) {
        Patient patient = patients.findById(id).orElseThrow(() -> ApiException.notFound("Patient not found"));
        patient.getUser().setActive(active);
        return patientView(patient);
    }

    @Transactional
    public DepartmentView createDepartment(DepartmentRequest request) {
        if (departments.existsByNameIgnoreCase(request.name().trim())) {
            throw ApiException.conflict("Department already exists");
        }
        Department department = departments.save(new Department(request.name().trim(), trimToNull(request.description())));
        return new DepartmentView(department.getId(), department.getName(), department.getDescription());
    }

    @Transactional
    public DoctorView createDoctor(DoctorRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        Department department = departments.findById(request.departmentId())
                .orElseThrow(() -> ApiException.notFound("Department not found"));
        UserAccount user = users.save(new UserAccount(email, passwordEncoder.encode(request.password()),
                Role.DOCTOR, request.name().trim()));
        Doctor doctor = doctors.save(new Doctor(user, department, request.name().trim(),
                trimToNull(request.qualification()), request.experienceYears(),
                request.consultationFee().setScale(2, RoundingMode.HALF_UP)));
        return doctorView(doctor);
    }

    @Transactional
    public DoctorView updateDoctor(Long id, DoctorUpdateRequest request) {
        Doctor doctor = doctors.findById(id).orElseThrow(() -> ApiException.notFound("Doctor not found"));
        Department department = departments.findById(request.departmentId())
                .orElseThrow(() -> ApiException.notFound("Department not found"));
        doctor.setName(request.name().trim());
        doctor.getUser().setName(request.name().trim());
        doctor.setDepartment(department);
        doctor.setQualification(trimToNull(request.qualification()));
        doctor.setExperienceYears(request.experienceYears());
        doctor.setConsultationFee(request.consultationFee().setScale(2, RoundingMode.HALF_UP));
        return doctorView(doctor);
    }

    @Transactional
    public DoctorView setDoctorActive(Long id, boolean active) {
        Doctor doctor = doctors.findById(id).orElseThrow(() -> ApiException.notFound("Doctor not found"));
        doctor.getUser().setActive(active);
        return doctorView(doctor);
    }

    @Transactional(readOnly = true)
    public DashboardView dashboard() {
        LocalDate today = LocalDate.now();
        BigDecimal revenue = bills.sumPaidRevenueBetween(today.withDayOfMonth(1), today.plusDays(1));
        return new DashboardView(patients.count(), doctors.count(),
                appointments.countByAppointmentDateAndStatusNot(today, AppointmentStatus.CANCELLED),
                revenue == null ? BigDecimal.ZERO : revenue,
                appointments.countByStatus(AppointmentStatus.PENDING),
                appointments.countByStatus(AppointmentStatus.COMPLETED));
    }

    @Transactional
    public void seedDepartment(String name) {
        if (!departments.existsByNameIgnoreCase(name)) {
            departments.save(new Department(name, "General " + name.toLowerCase(Locale.ROOT) + " care"));
        }
    }

    @Transactional
    public void seedAdmin(String email, String password) {
        if (!users.existsByEmailIgnoreCase(email)) {
            users.save(new UserAccount(normalizeEmail(email), passwordEncoder.encode(password), Role.ADMIN, "Hospital Admin"));
        }
    }

    private AuthResponse authResponse(UserAccount user) {
        return new AuthResponse(jwtService.issue(user), user.getRole(), user.getName(), user.getEmail());
    }

    private Doctor requireDoctor(Long id) {
        Doctor doctor = doctors.findById(id).orElseThrow(() -> ApiException.notFound("Doctor not found"));
        if (!doctor.getUser().isActive()) {
            throw ApiException.notFound("Doctor not found");
        }
        return doctor;
    }

    private Appointment requireAppointment(Long id) {
        return appointments.findById(id).orElseThrow(() -> ApiException.notFound("Appointment not found"));
    }

    private DoctorView doctorView(Doctor d) {
        return new DoctorView(d.getId(), d.getName(), d.getUser().getEmail(), d.getDepartment().getName(),
                d.getDepartment().getId(), d.getQualification(), d.getExperienceYears(), d.getConsultationFee(),
                d.getUser().isActive());
    }

    private PatientView patientView(Patient patient) {
        return new PatientView(patient.getId(), patient.getUser().getName(), patient.getUser().getEmail(),
                patient.getPhone(), patient.getDob(), patient.getGender(), patient.getBloodGroup(),
                patient.getAddress(), patient.getUser().isActive());
    }

    private AppointmentView appointmentView(Appointment a) {
        return new AppointmentView(a.getId(), a.getPatient().getUser().getName(),
                a.getPatient().getUser().getEmail(), a.getDoctor().getName(),
                a.getDoctor().getDepartment().getName(), a.getAppointmentDate(), a.getTimeSlot(),
                a.getStatus(), a.getReason());
    }

    private PrescriptionView prescriptionView(Prescription p) {
        Appointment a = p.getAppointment();
        return new PrescriptionView(p.getId(), a.getId(), a.getDoctor().getName(),
                a.getPatient().getUser().getName(), a.getAppointmentDate(), p.getDiagnosis(),
                p.getMedicines(), p.getNotes(), p.getCreatedAt());
    }

    private BillView billView(Bill b) {
        Appointment a = b.getAppointment();
        return new BillView(b.getId(), a.getId(), a.getPatient().getUser().getName(),
                a.getDoctor().getName(), b.getConsultationFee(), b.getOtherCharges(), b.getTax(),
                b.getTotalAmount(), b.getPaymentStatus(), b.getBillDate());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
