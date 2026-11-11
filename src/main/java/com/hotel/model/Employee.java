package com.hotel.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "employees")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int employeeId;

    @Column(nullable = false)
    private String name;

    private String phone;

    private String email;

    private String jobTitle;

    private LocalDate hireDate;

    @Column(precision = 10, scale = 2)
    private BigDecimal salary;

    @OneToOne(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @OneToMany(mappedBy = "assignedEmployee", fetch = FetchType.LAZY)
    private List<HousekeepingTask> assignedHousekeepingTasks = new ArrayList<>();

    @OneToMany(mappedBy = "assignedEmployee", fetch = FetchType.LAZY)
    private List<MaintenanceRequest> assignedMaintenanceRequests = new ArrayList<>();

    // Default Constructor
    public Employee() {
    }

    // Parameterized Constructor
    public Employee(String name, String phone, String email, String jobTitle, LocalDate hireDate, BigDecimal salary) {
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.jobTitle = jobTitle;
        this.hireDate = hireDate;
        this.salary = salary;
    }

    public Employee(String name, String phone, String email, String jobTitle, LocalDate hireDate, BigDecimal salary, User user) {
        this(name, phone, email, jobTitle, hireDate, salary);
        this.user = user;
        if (user != null) {
            user.setEmployee(this);
        }
    }

    // ================= Getters and Setters =================

    public int getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(int employeeId) {
        this.employeeId = employeeId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public LocalDate getHireDate() {
        return hireDate;
    }

    public void setHireDate(LocalDate hireDate) {
        this.hireDate = hireDate;
    }

    public BigDecimal getSalary() {
        return salary;
    }

    public void setSalary(BigDecimal salary) {
        this.salary = salary;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
        if (user != null && user.getEmployee() != this) {
            user.setEmployee(this);
        }
    }

    public List<HousekeepingTask> getAssignedHousekeepingTasks() {
        return assignedHousekeepingTasks;
    }

    public void setAssignedHousekeepingTasks(List<HousekeepingTask> assignedHousekeepingTasks) {
        this.assignedHousekeepingTasks = assignedHousekeepingTasks != null ? assignedHousekeepingTasks : new ArrayList<>();
    }

    public List<MaintenanceRequest> getAssignedMaintenanceRequests() {
        return assignedMaintenanceRequests;
    }

    public void setAssignedMaintenanceRequests(List<MaintenanceRequest> assignedMaintenanceRequests) {
        this.assignedMaintenanceRequests = assignedMaintenanceRequests != null ? assignedMaintenanceRequests : new ArrayList<>();
    }

    @Override
    public String toString() {
        return "Employee{" +
                "employeeId=" + employeeId +
                ", name='" + name + '\'' +
                ", jobTitle='" + jobTitle + '\'' +
                ", phone='" + phone + '\'' +
                ", email='" + email + '\'' +
                ", salary=" + salary +
                '}';
    }
}
