package com.hms.repository;

import com.hms.domain.Patient;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientRepository extends JpaRepository<Patient, Long> {
    Optional<Patient> findByUser_EmailIgnoreCase(String email);
}
