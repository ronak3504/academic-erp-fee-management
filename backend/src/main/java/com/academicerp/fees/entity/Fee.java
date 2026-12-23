package com.academicerp.fees.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "fees")
public class Fee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "fee_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Enumerated(EnumType.STRING)
    @Column(name = "fee_category", nullable = false, length = 30)
    private FeeCategory category;

    @Column(name = "description", nullable = false, length = 150)
    private String description;

    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "assignment_scope", nullable = false, length = 12)
    private AssignmentScope assignmentScope;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private Employee createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** Incremented by Hibernate on every update; a write based on an older version is rejected. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Fee() { }

    public Fee(Student student, FeeCategory category, String description, BigDecimal amount,
               AssignmentScope assignmentScope, Employee createdBy) {
        this.student = student;
        this.category = category;
        this.description = description;
        this.amount = amount;
        this.assignmentScope = assignmentScope;
        this.createdBy = createdBy;
    }

    @PrePersist
    void onCreate() { this.createdAt = LocalDateTime.now(); }

    @PreUpdate
    void onUpdate() { this.updatedAt = LocalDateTime.now(); }

    public void update(FeeCategory category, String description, BigDecimal amount) {
        this.category = category;
        this.description = description;
        this.amount = amount;
    }

    public Long getId() { return id; }
    public Student getStudent() { return student; }
    public FeeCategory getCategory() { return category; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public AssignmentScope getAssignmentScope() { return assignmentScope; }
    public Employee getCreatedBy() { return createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
