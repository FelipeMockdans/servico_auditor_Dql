package com.audit.dlq.infrastructure.persistence.repository;

import com.audit.dlq.infrastructure.persistence.entity.AuditRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repositório Spring Data JPA.
 *
 * Interface técnica de infraestrutura que provê operações CRUD sobre
 * AuditRecordEntity via Spring Data.
 *
 * Esta interface NÃO é exposta ao domínio diretamente. O adaptador
 * JpaAuditRecordRepository a utiliza internamente e implementa a porta
 * de saída do domínio (AuditRecordRepository).
 */
public interface SpringDataAuditRepository extends JpaRepository<AuditRecordEntity, UUID> {
}
