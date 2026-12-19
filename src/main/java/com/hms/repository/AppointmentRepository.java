package com.hms.repository;

import com.hms.domain.Appointment;
import com.hms.domain.AppointmentStatus;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    boolean existsByDoctor_IdAndAppointmentDateAndTimeSlotAndStatusNot(
            Long doctorId, LocalDate date, LocalTime timeSlot, AppointmentStatus status);
    List<Appointment> findByPatient_User_EmailIgnoreCaseOrderByAppointmentDateDescTimeSlotAsc(String email);
    List<Appointment> findByDoctor_User_EmailIgnoreCaseOrderByAppointmentDateAscTimeSlotAsc(String email);
    List<Appointment> findAllByOrderByAppointmentDateDescTimeSlotDesc();
    long countByAppointmentDateAndStatusNot(LocalDate date, AppointmentStatus status);
    long countByStatus(AppointmentStatus status);
}
