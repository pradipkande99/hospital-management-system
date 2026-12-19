package com.hms.repository;

import com.hms.domain.Prescription;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {
    List<Prescription> findByAppointment_Patient_User_EmailIgnoreCaseOrderByCreatedAtDesc(String email);
    Optional<Prescription> findByAppointment_Id(Long appointmentId);
}
