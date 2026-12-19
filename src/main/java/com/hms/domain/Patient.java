package com.hms.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "patients")
public class Patient {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "patient_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserAccount user;

    private LocalDate dob;
    @Column(length = 10)
    private String gender;
    @Column(name = "blood_group", length = 5)
    private String bloodGroup;
    @Column(length = 15)
    private String phone;
    @Column(length = 255)
    private String address;

    protected Patient() {}

    public Patient(UserAccount user, LocalDate dob, String gender, String bloodGroup, String phone, String address) {
        this.user = user;
        this.dob = dob;
        this.gender = gender;
        this.bloodGroup = bloodGroup;
        this.phone = phone;
        this.address = address;
    }

    public Long getId() { return id; }
    public UserAccount getUser() { return user; }
    public LocalDate getDob() { return dob; }
    public String getGender() { return gender; }
    public String getBloodGroup() { return bloodGroup; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public void setDob(LocalDate dob) { this.dob = dob; }
    public void setGender(String gender) { this.gender = gender; }
    public void setBloodGroup(String bloodGroup) { this.bloodGroup = bloodGroup; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setAddress(String address) { this.address = address; }
}
