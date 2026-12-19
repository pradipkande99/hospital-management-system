package com.hms.repository;

import com.hms.domain.Bill;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BillRepository extends JpaRepository<Bill, Long> {
    List<Bill> findByAppointment_Patient_User_EmailIgnoreCaseOrderByBillDateDesc(String email);
    List<Bill> findAllByOrderByBillDateDesc();
    boolean existsByAppointment_Id(Long appointmentId);
    @Query("select sum(b.totalAmount) from Bill b where b.billDate >= :from and b.billDate < :until and b.paymentStatus = com.hms.domain.PaymentStatus.PAID")
    BigDecimal sumPaidRevenueBetween(LocalDate from, LocalDate until);
}
