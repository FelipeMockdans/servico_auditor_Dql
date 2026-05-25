package com.audit.dlq.infrastructure.persistence.repository;

import com.audit.dlq.application.port.AuditRecordRepository;
import com.audit.dlq.domain.model.AuditRecord;
import com.audit.dlq.infrastructure.mapper.AuditRecordMapper;
import com.audit.dlq.infrastructure.persistence.entity.AuditRecordEntity;
import org.springframework.stereotype.Component;

/**
 * Adaptador de saída (Output Adapter) da Arquitetura Hexagonal.
 *
 * Implementa a porta de saída (AuditRecordRepository) definida pelo domínio,
 * fazendo a ponte entre o modelo de domínio e a tecnologia de persistência (JPA).
 *
 * Responsabilidades:
 * 1. Recebe o objeto de domínio (AuditRecord)
 * 2. Converte para entidade JPA via Mapper
 * 3. Persiste usando o repositório Spring Data
 * 4. Converte o resultado de volta para domínio
 *
 * O domínio nunca sabe que estamos usando JPA ou H2.
 * Poderíamos trocar para MongoDB, Redis, ou qualquer outro banco
 * apenas substituindo esta classe, sem tocar no domínio.
 */
@Component
public class JpaAuditRecordRepository implements AuditRecordRepository {

    private final SpringDataAuditRepository springDataAuditRepository;
    private final AuditRecordMapper mapper;

    public JpaAuditRecordRepository(SpringDataAuditRepository springDataAuditRepository,
                                    AuditRecordMapper mapper) {
        this.springDataAuditRepository = springDataAuditRepository;
        this.mapper = mapper;
    }

    @Override
    public AuditRecord save(AuditRecord record) {
        AuditRecordEntity entity = mapper.toEntity(record);
        AuditRecordEntity savedEntity = springDataAuditRepository.save(entity);
        return mapper.toDomain(savedEntity);
    }
}
