package com.audit.dlq.infrastructure.messaging;

import com.audit.dlq.application.usecase.ProcessDlqMessageUseCase;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.awspring.cloud.sqs.annotation.SqsListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;


@Component
public class DlqMessageListener {

    private static final Logger log = LoggerFactory.getLogger(DlqMessageListener.class);

    private final ProcessDlqMessageUseCase processUseCase;
    private final ObjectMapper objectMapper;

    @Value("${dlq.queue.name}")
    private String queueName;

    public DlqMessageListener(ProcessDlqMessageUseCase processUseCase,
                               ObjectMapper objectMapper) {
        this.processUseCase = processUseCase;
        this.objectMapper = objectMapper;
    }

    /**
     * Listener da DLQ.
     *
     * O nome da fila é configurado via application.properties (dlq.queue.name).
     * A mensagem recebida tem o formato:
     * {
     *   "zipCode": "80010000",
     *   "customerId": 1,
     *   "orderItems": [{"sku": 1, "amount": 5}, {"sku": 2, "amount": 3}],
     *   "origin": "SQS_QUEUE",
     *   "occurredAt": "2024-05-20T14:30:00Z"
     * }
     *
     * @param rawMessage 
     */
    @SqsListener("${dlq.queue.name}")
    public void onMessage(String rawMessage) {
        log.info("Mensagem recebida da DLQ [{}]: {}", queueName, rawMessage);

        try {
            
            List<Map<String, Object>> orderItems = extractOrderItems(rawMessage);

            processUseCase.execute(queueName, rawMessage, orderItems);

            log.info("Mensagem auditada com sucesso. Será removida da DLQ.");

        } catch (Exception e) {
            
            log.error("Erro ao processar mensagem da DLQ. Mensagem NÃO será removida.", e);
            throw new RuntimeException("Falha ao auditar mensagem da DLQ", e);
        }
    }

    
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> extractOrderItems(String rawMessage) {
        try {
            Map<String, Object> messageMap = objectMapper.readValue(
                    rawMessage,
                    new TypeReference<Map<String, Object>>() {}
            );
            Object items = messageMap.get("orderItems");
            if (items instanceof List) {
                return (List<Map<String, Object>>) items;
            }
        } catch (Exception e) {
            log.warn("Não foi possível parsear o payload para extrair orderItems. Usando severidade LOW.", e);
        }
        return Collections.emptyList();
    }
}
