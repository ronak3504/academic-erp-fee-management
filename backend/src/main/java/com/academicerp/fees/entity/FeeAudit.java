package com.academicerp.fees.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** Append-only record of who changed a fee, when, and its values before and after. */
@Entity
@Immutable
@Table(name = "fee_audit")
public class FeeAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_id")
    private Long id;

    /** Plain id, not a relation: the history must outlive a deleted fee. */
    @Column(name = "fee_id", nullable = false)
    private Long feeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 10)
    private AuditAction action;

    @Column(name = "actor_email", nullable = false, length = 120)
    private String actorEmail;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_snapshot")
    private FeeSnapshot before;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_snapshot")
    private FeeSnapshot after;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected FeeAudit() { }

    private FeeAudit(Long feeId, AuditAction action, String actorEmail, FeeSnapshot before, FeeSnapshot after) {
        this.feeId = feeId;
        this.action = action;
        this.actorEmail = actorEmail;
        this.before = before;
        this.after = after;
        this.createdAt = LocalDateTime.now();
    }

    public static FeeAudit created(Fee fee, String actorEmail) {
        return new FeeAudit(fee.getId(), AuditAction.CREATE, actorEmail, null, FeeSnapshot.of(fee));
    }

    public static FeeAudit updated(Fee fee, FeeSnapshot before, String actorEmail) {
        return new FeeAudit(fee.getId(), AuditAction.UPDATE, actorEmail, before, FeeSnapshot.of(fee));
    }

    public static FeeAudit deleted(Fee fee, String actorEmail) {
        return new FeeAudit(fee.getId(), AuditAction.DELETE, actorEmail, FeeSnapshot.of(fee), null);
    }
}
