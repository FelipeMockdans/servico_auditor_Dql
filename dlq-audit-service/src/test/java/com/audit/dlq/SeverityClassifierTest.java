package com.audit.dlq;

import com.audit.dlq.domain.model.ErrorSeverity;
import com.audit.dlq.domain.service.SeverityClassifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;


class SeverityClassifierTest {

    private SeverityClassifier classifier;

    @BeforeEach
    void setUp() {
        classifier = new SeverityClassifier();
    }

    @Test
    @DisplayName("Deve retornar HIGH quando total de itens for maior que 100")
    void shouldReturnHighWhenTotalItemsAbove100() {
        List<Map<String, Object>> items = List.of(
                Map.of("sku", 1, "amount", 60),
                Map.of("sku", 2, "amount", 50)  // total = 110
        );
        assertEquals(ErrorSeverity.HIGH, classifier.classify(items));
    }

    @Test
    @DisplayName("Deve retornar MEDIUM quando total de itens for exatamente 100")
    void shouldReturnMediumWhenTotalItemsIs100() {
        List<Map<String, Object>> items = List.of(
                Map.of("sku", 1, "amount", 50),
                Map.of("sku", 2, "amount", 50)  // total = 100
        );
        assertEquals(ErrorSeverity.MEDIUM, classifier.classify(items));
    }

    @Test
    @DisplayName("Deve retornar MEDIUM quando total de itens for exatamente 50")
    void shouldReturnMediumWhenTotalItemsIs50() {
        List<Map<String, Object>> items = List.of(
                Map.of("sku", 1, "amount", 50)  // total = 50
        );
        assertEquals(ErrorSeverity.MEDIUM, classifier.classify(items));
    }

    @Test
    @DisplayName("Deve retornar LOW quando total de itens for menor que 50")
    void shouldReturnLowWhenTotalItemsBelow50() {
        List<Map<String, Object>> items = List.of(
                Map.of("sku", 1, "amount", 5),
                Map.of("sku", 2, "amount", 3)  // total = 8
        );
        assertEquals(ErrorSeverity.LOW, classifier.classify(items));
    }

    @Test
    @DisplayName("Deve retornar LOW para lista nula")
    void shouldReturnLowForNullList() {
        assertEquals(ErrorSeverity.LOW, classifier.classify(null));
    }

    @Test
    @DisplayName("Deve retornar LOW para lista vazia")
    void shouldReturnLowForEmptyList() {
        assertEquals(ErrorSeverity.LOW, classifier.classify(List.of()));
    }
}
