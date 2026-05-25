package com.audit.dlq.application.usecase;

import com.audit.dlq.application.port.AuditRecordRepository;
import com.audit.dlq.domain.model.AuditRecord;
import com.audit.dlq.domain.model.ErrorSeverity;
import com.audit.dlq.domain.service.SeverityClassifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class ProcessDlqMessageUseCase {

    private static final Logger log = LoggerFactory.getLogger(ProcessDlqMessageUseCase.class);

    private final SeverityClassifier severityClassifier;
    private final AuditRecordRepository auditRecordRepository;

    public ProcessDlqMessageUseCase(SeverityClassifier severityClassifier,
                                    AuditRecordRepository auditRecordRepository) {
        this.severityClassifier = severityClassifier;
        this.auditRecordRepository = auditRecordRepository;
    }

    /**
     * Executa o caso de uso de auditoria de mensagem DLQ.
     *
     * @param queueName  nome da fila DLQ de origem
     * @param rawPayload conteúdo bruto da mensagem em string
     * @param orderItems itens do pedido para cálculo de severidade
     * @return registro de auditoria criado e persistido
     */
    @Transactional
    public AuditRecord execute(String queueName, String rawPayload, List<Map<String, Object>> orderItems) {
        log.info("Iniciando auditoria de mensagem da fila: {}", queueName);

        
        ErrorSeverity severity = severityClassifier.classify(orderItems);
        log.info("Severidade calculada: {} (total de itens analisados)", severity);

        
        AuditRecord record = AuditRecord.create(queueName, rawPayload, severity);

       
        AuditRecord saved = auditRecordRepository.save(record);
        log.info("Registro de auditoria salvo com ID: {} | Status: {} | Severidade: {}",
                saved.getErrorId(), saved.getStatus(), saved.getSeverity());

        return saved;
    }
}
