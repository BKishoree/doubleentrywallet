package com.doublentrywallet.account_service.core.entity;

import com.doublentrywallet.account_service.core.constant.IdempotentStatusConstant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.SuperBuilder;

@Entity
@Table(
    name = "idempotent", 
    schema = "dle", 
    uniqueConstraints = {
        @UniqueConstraint(name="idem_key_constraint_ky", columnNames = {"idem_key", "phone_number"})
    })
@AllArgsConstructor
@NoArgsConstructor
@SuperBuilder
public class Idempotent extends BaseEntity{
    @Column(name = "idem_key", nullable = false, columnDefinition = "TEXT")
    private String idempotentKey;

    @Column(name = "idem_hash", nullable = false, columnDefinition = "TEXT")
    private String idempotentHash;

    @Column(name = "idem_status", nullable = false, columnDefinition = "TEXT")
    @Enumerated(value = EnumType.STRING)
    private IdempotentStatusConstant idempotentStatus;

    @Column(name = "phone_number", nullable = false)
    private String phoneNumber;
}
