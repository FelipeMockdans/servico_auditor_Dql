package com.audit.dlq.application.port;

import com.audit.dlq.domain.model.AuditRecord;


public interface AuditRecordRepository {

    /**
     * Persiste um registro de auditoria de forma segura.
     * A mensagem da DLQ só deve ser confirmada (acknowledged) APÓS
     * este método retornar com sucesso.
     *
     * @param record o registro de auditoria a ser salvo
     * @return o registro salvo
     */
    AuditRecord save(AuditRecord record);
}
