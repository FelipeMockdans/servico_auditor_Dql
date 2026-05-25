# DLQ Audit Service

Serviço independente responsável por consumir mensagens da Dead Letter Queue (DLQ) do AWS SQS, aplicar triagem de severidade e persistir registros de auditoria em banco de dados.

---

## Como Executar

### Pré-requisitos

- Java 17+
- Maven 3.8+
- Credenciais AWS configuradas (ou LocalStack)

### Variáveis de ambiente

```bash
# AWS (produção)
export AWS_ACCESS_KEY_ID=sua_access_key
export AWS_SECRET_ACCESS_KEY=sua_secret_key
export DLQ_QUEUE_NAME=T0XN_seu_nome_DLQ

# LocalStack (desenvolvimento local)
# Adicione ao application.properties:
# spring.cloud.aws.endpoint=http://localhost:4566
# spring.cloud.aws.credentials.access-key=test
# spring.cloud.aws.credentials.secret-key=test
```

### Executar

```bash
mvn spring-boot:run
```

### Console H2 (banco em memória)

Acesse: `http://localhost:8081/h2-console`
- JDBC URL: `jdbc:h2:mem:dlqauditdb`
- User: `sa`
- Password: *(vazio)*

---

## Esquema do Banco de Dados

```sql
CREATE TABLE audit_records (
    error_id    UUID        NOT NULL PRIMARY KEY,
    queue_name  VARCHAR     NOT NULL,
    payload     TEXT        NOT NULL,
    timestamp   TIMESTAMP   NOT NULL,
    status      VARCHAR     NOT NULL,
    severity    VARCHAR     NOT NULL
);
```

### Exemplo de registro salvo

```json
{
  "errorId": "550e8400-e29b-41d4-a716-446655440000",
  "queueName": "T0XN_joao_DLQ",
  "payload": "{ \"zipCode\": \"80010000\", \"customerId\": 1, ... }",
  "timestamp": "2026-05-07T14:30:00Z",
  "status": "PENDING_ANALYSIS",
  "severity": "HIGH"
}
```

---

## Regra de Triagem de Severidade

| Total de Itens do Pedido | Severidade  |
|:------------------------:|:-----------:|
| > 100                    | `HIGH`      |
| 50 a 100 (inclusive)     | `MEDIUM`    |
| < 50                     | `LOW`       |

---

## Justificativa Arquitetural

### Arquitetura escolhida: Hexagonal (Ports & Adapters)

Este serviço utiliza **Arquitetura Hexagonal**, também chamada de *Ports and Adapters*, proposta por Alistair Cockburn.

---

### Por que Hexagonal e não MVC ou Layered?

#### O problema com MVC neste contexto

O padrão **MVC** é orientado a interfaces visuais (Model → View → Controller). Este serviço **não possui interface web** — ele é acionado por eventos de fila. Adaptar MVC aqui seria forçar um padrão que não mapeia bem ao problema: não há "View", e o "Controller" seria um Listener de SQS. A semântica seria inadequada.

#### O problema com Layered Architecture simples

A **Arquitetura em Camadas** tradicional (Presentation → Business → Data) funciona bem para CRUD simples, mas tende a criar **acoplamento de cima para baixo**: camadas superiores dependem das inferiores, e todas dependem dos detalhes técnicos (JPA, SQS, etc.). Neste serviço, a regra de negócio (triagem de severidade) é o que mais importa. Em Layered tradicional, o domínio acaba "contaminado" por anotações JPA ou imports do Spring.

#### Por que Hexagonal resolve esses problemas aqui

O modelo de **Ports & Adapters** inverte as dependências: o domínio fica no centro e **nada externo entra no domínio sem passar por uma porta (interface)**. Isso é perfeito para este serviço porque:

1. **A tecnologia de entrada é uma fila** (SQS), não uma requisição HTTP. Com Hexagonal, o listener SQS é apenas mais um "adaptador de entrada" — se amanhã precisarmos consumir de Kafka ou RabbitMQ, só trocamos o adaptador sem tocar no domínio.

2. **A tecnologia de saída é um banco de dados** que pode mudar. Hoje é H2 (dev) / Postgres (prod). Com a porta `AuditRecordRepository` como interface, poderíamos trocar para MongoDB ou outro banco apenas implementando um novo adaptador.

3. **A regra de negócio (SeverityClassifier) é testável de forma totalmente isolada** — sem Spring Context, sem banco, sem fila. É um POJO puro. Isso é a grande vantagem do Hexagonal.

---

### Estrutura de Pacotes e Justificativa de cada decisão

```
src/main/java/com/audit/dlq/
│
├── domain/                          ← Núcleo do hexágono
│   ├── model/
│   │   ├── AuditRecord.java         ← Entidade de domínio pura (sem @Entity)
│   │   └── ErrorSeverity.java       ← Enum de domínio
│   └── service/
│       └── SeverityClassifier.java  ← Regra de negócio: triagem de severidade
│
├── application/                     ← Orquestração (casos de uso)
│   ├── port/
│   │   └── AuditRecordRepository.java  ← Porta de saída (interface)
│   └── usecase/
│       └── ProcessDlqMessageUseCase.java ← Coordena o fluxo principal
│
└── infrastructure/                  ← Adaptadores externos
    ├── messaging/
    │   └── DlqMessageListener.java  ← Adaptador de entrada: SQS
    ├── persistence/
    │   ├── entity/
    │   │   └── AuditRecordEntity.java  ← Entidade JPA (separada do domínio)
    │   └── repository/
    │       ├── SpringDataAuditRepository.java ← Interface Spring Data
    │       └── JpaAuditRecordRepository.java  ← Adaptador de saída: implementa a porta
    ├── mapper/
    │   └── AuditRecordMapper.java   ← Converte entre domínio e JPA
    └── config/
```

---

### Decisões de design detalhadas

#### `AuditRecord` vs `AuditRecordEntity` — Por que duas classes?

Esta é a decisão mais questionada em projetos que adotam Hexagonal. A resposta é: **elas têm responsabilidades completamente diferentes**.

- `AuditRecord` é o **modelo de domínio**. Ele encapsula as regras de criação (factory method `create()`), garante que `errorId` seja sempre um UUID gerado, que `status` seja sempre `"PENDING_ANALYSIS"`, e que `timestamp` seja o momento atual. Ele não sabe nada sobre banco de dados.

- `AuditRecordEntity` é o **modelo técnico de persistência**. Ele tem `@Entity`, `@Column`, `@Enumerated` — anotações que o domínio nunca deve ver. Se um dia precisarmos renomear a coluna `queue_name` para `source_queue`, só mudamos `AuditRecordEntity`, sem tocar em `AuditRecord`.

#### Por que `AuditRecordRepository` é uma interface no pacote `application`?

Esta interface é uma **porta de saída** (*output port*). Ela é definida pela **camada de aplicação** porque é o domínio que decide o que precisa — não a infraestrutura. A implementação (`JpaAuditRecordRepository`) fica na infraestrutura e implementa essa interface. Isso segue o **Princípio de Inversão de Dependência (DIP)**: módulos de alto nível (domínio/aplicação) não dependem de módulos de baixo nível (JPA), mas de abstrações.

#### Por que `ProcessDlqMessageUseCase` e não uma `@Service` direta?

O caso de uso **orquestra**, mas não contém regras de negócio. Ele chama `SeverityClassifier` (domínio) e `AuditRecordRepository` (porta). Isso é deliberado: se a regra de severidade mudar, muda-se apenas `SeverityClassifier`. Se o banco mudar, muda-se apenas o adaptador. O caso de uso coordena sem acumular responsabilidades.

#### Por que o `DlqMessageListener` é um adaptador de entrada e não o ponto central?

O listener SQS é apenas um **mecanismo de entrega de eventos**. Ele não sabe nada sobre triagem de severidade ou como salvar no banco. Ele apenas converte a mensagem SQS (tecnologia externa) em uma chamada ao caso de uso (domínio). Se amanhã precisarmos adicionar uma API REST para processar mensagens manualmente, criamos um `AuditController` que também chama `ProcessDlqMessageUseCase` — o domínio não muda nada.

#### Por que `@Transactional` no caso de uso e não no listener?

A transação pertence à **camada de aplicação** porque é uma regra de negócio: *"o salvamento deve ser atômico"*. Se colocássemos `@Transactional` no listener, estaríamos misturando preocupações de infraestrutura (SQS) com regras de consistência (banco). Como o Spring Cloud AWS só faz o `acknowledge` da mensagem SQS após o método do listener retornar sem exceção, e o método lança exceção se a transação JPA falhar, temos a garantia: **mensagem só sai da DLQ se o banco confirmar o commit**.

---

### Fluxo de uma mensagem

```
SQS DLQ
   │
   ▼
DlqMessageListener     ← Adaptador de entrada (infraestrutura)
   │  recebe String bruta, extrai orderItems
   ▼
ProcessDlqMessageUseCase  ← Orquestração (aplicação)
   │  @Transactional
   ├──► SeverityClassifier.classify()  ← Regra de negócio (domínio)
   │       retorna HIGH/MEDIUM/LOW
   ├──► AuditRecord.create()           ← Factory do domínio
   └──► AuditRecordRepository.save()   ← Porta de saída
            │
            ▼
       JpaAuditRecordRepository  ← Adaptador de saída (infraestrutura)
            │  converte via Mapper
            ▼
       AuditRecordEntity + SpringDataAuditRepository
            │
            ▼
       Banco de Dados (H2 / Postgres)
            │
   [commit OK] → acknowledge SQS → mensagem removida da DLQ ✓
   [commit falhou] → exceção → mensagem permanece na DLQ ✓
```

---

### Resumo das vantagens desta escolha para este serviço específico

| Aspecto | Benefício Concreto |
|---|---|
| Testabilidade | `SeverityClassifier` testado sem Spring, sem banco, sem SQS |
| Isolamento | Domínio sem `import org.springframework.*` ou `import jakarta.persistence.*` |
| Flexibilidade | Trocar H2 por Postgres, ou SQS por Kafka, sem tocar no domínio |
| Clareza de responsabilidades | Cada classe tem uma razão clara para existir e mudar |
| Manutenção | Regras de negócio e detalhes técnicos nunca se misturam |

A Arquitetura Hexagonal pode parecer "excessiva" para um serviço pequeno, mas é exatamente em serviços de responsabilidade única — como este — que ela brilha: o domínio é pequeno, limpo, e protegido de qualquer contaminação tecnológica.
