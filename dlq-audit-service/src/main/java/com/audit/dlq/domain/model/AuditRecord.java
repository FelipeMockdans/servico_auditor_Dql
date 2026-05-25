package com.audit.dlq.domain.model;

import java.time.Instant;
import java.util.UUID;


public class AuditRecord {

    private final UUID errorId;
    private final String queueName;
    private final String payload;
    private final Instant timestamp;
    private final String status;
    private final ErrorSeverity severity;

    // Construtor privado - criação controlada via factory method
    private AuditRecord(UUID errorId, String queueName, String payload,
                        Instant timestamp, String status, ErrorSeverity severity) {
        this.errorId = errorId;
        this.queueName = queueName;
        this.payload = payload;
        this.timestamp = timestamp;
        this.status = status;
        this.severity = severity;
    }

    /**
     * Factory method que cria um novo registro de auditoria.
     * O errorId e o timestamp são gerados automaticamente.
     * O status é sempre inicializado como "PENDING_ANALYSIS".
     *
     * @param queueName nome da fila DLQ de origem
     * @param payload   conteúdo bruto da mensagem em string
     * @param severity  severidade calculada pela regra de negócio
     * @return novo AuditRecord pronto para persistência
     */
    public static AuditRecord create(String queueName, String payload, ErrorSeverity severity) {
        return new AuditRecord(
                UUID.randomUUID(),
                queueName,
                payload,
                Instant.now(),
                "PENDING_ANALYSIS",
                severity
        );
    }

    public UUID getErrorId() {
        return errorId;
    }

    public String getQueueName() {
        return queueName;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getStatus() {
        return status;
    }

    public ErrorSeverity getSeverity() {
        return severity;
    }
}
