package com.hms.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "doctors")
public class Doctor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "doctor_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserAccount user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dept_id", nullable = false)
    private Department department;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 100)
    private String qualification;

    @Column(name = "experience_years", nullable = false)
    private int experienceYears;

    @Column(name = "consultation_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal consultationFee;

    protected Doctor() {}

    public Doctor(UserAccount user, Department department, String name, String qualification,
                  int experienceYears, BigDecimal consultationFee) {
        this.user = user;
        this.department = department;
        this.name = name;
        this.qualification = qualification;
        this.experienceYears = experienceYears;
        this.consultationFee = consultationFee;
    }

    public Long getId() { return id; }
    public UserAccount getUser() { return user; }
    public Department getDepartment() { return department; }
    public String getName() { return name; }
    public String getQualification() { return qualification; }
    public int getExperienceYears() { return experienceYears; }
    public BigDecimal getConsultationFee() { return consultationFee; }
    public void setDepartment(Department department) { this.department = department; }
    public void setName(String name) { this.name = name; }
    public void setQualification(String qualification) { this.qualification = qualification; }
    public void setExperienceYears(int experienceYears) { this.experienceYears = experienceYears; }
    public void setConsultationFee(BigDecimal consultationFee) { this.consultationFee = consultationFee; }
}
