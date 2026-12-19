package com.hms.repository;

import com.hms.domain.Doctor;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    List<Doctor> findAllByOrderByNameAsc();
    List<Doctor> findByDepartment_IdOrderByNameAsc(Long departmentId);
    List<Doctor> findAllByUser_ActiveTrueOrderByNameAsc();
    List<Doctor> findByDepartment_IdAndUser_ActiveTrueOrderByNameAsc(Long departmentId);
    Optional<Doctor> findByUser_EmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.id = :id")
    Optional<Doctor> findLockedById(@Param("id") Long id);
}
