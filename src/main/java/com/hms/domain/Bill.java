package com.hms.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "bills")
public class Bill {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "bill_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appt_id", nullable = false, unique = true)
    private Appointment appointment;

    @Column(name = "consultation_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal consultationFee;

    @Column(name = "other_charges", nullable = false, precision = 10, scale = 2)
    private BigDecimal otherCharges;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal tax;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 10)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    @Column(name = "bill_date", nullable = false)
    private LocalDate billDate = LocalDate.now();

    protected Bill() {}

    public Bill(Appointment appointment, BigDecimal consultationFee, BigDecimal otherCharges,
                BigDecimal tax, BigDecimal totalAmount) {
        this.appointment = appointment;
        this.consultationFee = consultationFee;
        this.otherCharges = otherCharges;
        this.tax = tax;
        this.totalAmount = totalAmount;
    }

    public Long getId() { return id; }
    public Appointment getAppointment() { return appointment; }
    public BigDecimal getConsultationFee() { return consultationFee; }
    public BigDecimal getOtherCharges() { return otherCharges; }
    public BigDecimal getTax() { return tax; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public LocalDate getBillDate() { return billDate; }
    public void setPaymentStatus(PaymentStatus paymentStatus) { this.paymentStatus = paymentStatus; }
}
