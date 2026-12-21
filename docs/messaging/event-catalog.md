
# CommerceFlow — Catálogo de Eventos

- **Status:** Proposed
- **Data:** 2026-12-21
- **Broker:** RabbitMQ
- **Exchange principal:** `commerce.events`
- **Formato:** JSON UTF-8
- **Versão inicial dos contratos:** v1

## 1. Objetivo

Este documento define os contratos dos eventos de domínio utilizados na comunicação assíncrona entre os microsserviços do CommerceFlow.

Os contratos estabelecem:

- Envelope comum de eventos.
- Identificação e versionamento.
- Payloads dos eventos iniciais.
- Produtores e consumidores.
- Convenções de roteamento.
- Regras de compatibilidade.

Os eventos representam fatos de negócio que já ocorreram e foram persistidos com sucesso.

A implementação de publicação e consumo será realizada nas issues seguintes da Epic 06.

## 2. Envelope padrão

Todos os eventos deverão utilizar o mesmo envelope:

| Campo | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| `eventId` | UUID | Sim | Identificador único do evento. |
| `eventType` | String | Sim | Nome do evento, sem o sufixo de versão. |
| `eventVersion` | Integer | Sim | Versão principal do contrato. |
| `occurredAt` | DateTime | Sim | Data e hora da ocorrência em UTC. |
| `producer` | String | Sim | Serviço responsável pela publicação. |
| `aggregateType` | String | Sim | Tipo da entidade de negócio. |
| `aggregateId` | UUID | Sim | Identificador da entidade de negócio. |
| `aggregateVersion` | Integer | Sim | Sequência de alteração da entidade. |
| `correlationId` | UUID | Sim | Identificador que relaciona eventos da mesma operação. |
| `causationId` | UUID ou null | Sim | Identificador do evento que causou o atual. |
| `payload` | Object | Sim | Dados específicos do evento. |

### Exemplo de envelope

```json
{
  "eventId": "b6f0f381-0cc7-42eb-8fbd-c1f9b9e30101",
  "eventType": "inventory.reserved",
  "eventVersion": 1,
  "occurredAt": "2026-12-21T20:30:00Z",
  "producer": "inventory-service",
  "aggregateType": "InventoryReservation",
  "aggregateId": "c00b7a8e-bc59-4d2e-bbde-f7b83dcb1001",
  "aggregateVersion": 1,
  "correlationId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
  "causationId": "d22c7a8e-bc59-4d2e-bbde-f7b83dcb3001",
  "payload": {
    "reservationId": "c00b7a8e-bc59-4d2e-bbde-f7b83dcb1001",
    "orderId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
    "productId": "7510b111-d8e4-46e9-b530-6c0c9ea844b6",
    "quantity": 2,
    "status": "ACTIVE",
    "expiresAt": "2026-12-21T20:45:00Z"
  }
}
```

## 3. Regras de identificação e correlação

### eventId

- Cada publicação deverá possuir um UUID próprio.
- Uma nova ocorrência de negócio recebe um novo `eventId`.
- Uma retransmissão da mesma ocorrência deverá preservar o `eventId` original.

### eventType e eventVersion

O `eventType` identifica o evento sem a versão.

Exemplo:

- `eventType`: `order.created`
- `eventVersion`: `1`
- Routing key: `order.created.v1`

A versão do evento não deve ser confundida com `aggregateVersion`.

### aggregateVersion

Identifica a sequência de alterações do agregado de negócio.

A sequência deve ser monotônica para o mesmo `aggregateId`.

Ela permite identificar eventos atrasados ou recebidos fora da sequência esperada.

### correlationId

Relaciona eventos pertencentes ao mesmo fluxo de negócio.

No fluxo de checkout, o mesmo `correlationId` deverá ser propagado durante a execução da Saga do pedido.

### causationId

Identifica o evento que originou diretamente o evento atual.

Para eventos iniciais, sem evento anterior, o valor será `null`.

### occurredAt

Deverá utilizar ISO 8601 em UTC, com sufixo `Z`.

Exemplo:

`2026-12-21T20:30:00Z`

## 4. Catálogo inicial de eventos

Os eventos abaixo representam os contratos iniciais planejados.

Ainda não existem publicadores e consumidores implementados para todos eles. Essa implementação ocorrerá nas issues posteriores.

### 4.1 Order Service

#### order.created.v1

**Descrição:** informa que um pedido foi criado e persistido.

- Produtor: `order-service`
- Consumidor: `notification-service`
- Agregado: `Order`
- aggregateId: `orderId`

Payload:

```json
{
  "orderId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
  "userId": "e31b7a8e-bc59-4d2e-bbde-f7b83dcb4001"
}
```

O evento será publicado somente após o commit da criação do pedido.

#### order.confirmed.v1

**Descrição:** informa que o pedido foi confirmado após a conclusão das etapas necessárias do processamento.

- Produtor: `order-service`
- Consumidor: `notification-service`
- Agregado: `Order`
- aggregateId: `orderId`

Payload:

```json
{
  "orderId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
  "userId": "e31b7a8e-bc59-4d2e-bbde-f7b83dcb4001"
}
```

#### order.cancelled.v1

**Descrição:** informa que um pedido foi cancelado e sua transição de estado foi persistida.

- Produtor: `order-service`
- Consumidor: `notification-service`
- Agregado: `Order`
- aggregateId: `orderId`

Payload:

```json
{
  "orderId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
  "userId": "e31b7a8e-bc59-4d2e-bbde-f7b83dcb4001",
  "reasonCode": "PAYMENT_REJECTED"
}
```

Valores iniciais de `reasonCode`:

- `CUSTOMER_REQUESTED`
- `INVENTORY_UNAVAILABLE`
- `PAYMENT_REJECTED`
- `RESERVATION_EXPIRED`
- `ADMIN_CANCELLED`

### 4.2 Inventory Service

#### inventory.reserved.v1

**Descrição:** informa que uma reserva de estoque foi criada e persistida com sucesso.

- Produtor: `inventory-service`
- Consumidor: `order-service`
- Agregado: `InventoryReservation`
- aggregateId: `reservationId`

Payload:

```json
{
  "reservationId": "c00b7a8e-bc59-4d2e-bbde-f7b83dcb1001",
  "orderId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
  "productId": "7510b111-d8e4-46e9-b530-6c0c9ea844b6",
  "quantity": 2,
  "status": "ACTIVE",
  "expiresAt": "2026-12-21T20:45:00Z"
}
```

O `orderId` deverá identificar o pedido relacionado à reserva. Para reservas manuais sem pedido associado, poderá ser `null`.

Uma reserva vinculada a um pedido deverá propagar o mesmo `correlationId` do fluxo de checkout.

#### inventory.released.v1

**Descrição:** informa que uma reserva ativa foi liberada e persistida.

- Produtor: `inventory-service`
- Consumidor: `order-service`
- Agregado: `InventoryReservation`
- aggregateId: `reservationId`

Payload:

```json
{
  "reservationId": "c00b7a8e-bc59-4d2e-bbde-f7b83dcb1001",
  "orderId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
  "productId": "7510b111-d8e4-46e9-b530-6c0c9ea844b6",
  "quantity": 2,
  "status": "RELEASED",
  "releasedAt": "2026-12-21T20:35:00Z"
}
```

#### inventory.reservation.expired.v1

**Descrição:** informa que uma reserva expirou e seu estado foi persistido como `EXPIRED`.

- Produtor: `inventory-service`
- Consumidor: `order-service`
- Agregado: `InventoryReservation`
- aggregateId: `reservationId`

Payload:

```json
{
  "reservationId": "c00b7a8e-bc59-4d2e-bbde-f7b83dcb1001",
  "orderId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
  "productId": "7510b111-d8e4-46e9-b530-6c0c9ea844b6",
  "quantity": 2,
  "status": "EXPIRED",
  "expiresAt": "2026-12-21T20:45:00Z"
}
```

Os estados utilizados seguem o domínio atual do Inventory Service:

- `ACTIVE`
- `RELEASED`
- `EXPIRED`

### 4.3 Payment Service

#### payment.approved.v1

**Descrição:** informa que uma tentativa de pagamento foi aprovada.

- Produtor: `payment-service`
- Consumidor: `order-service`
- Agregado: `Payment`
- aggregateId: `paymentId`

Payload:

```json
{
  "paymentId": "f44c7a8e-bc59-4d2e-bbde-f7b83dcb5001",
  "orderId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
  "amount": "129.90",
  "currency": "BRL",
  "status": "APPROVED"
}
```

O valor `BRL` é ilustrativo. A regra de moeda e arredondamento será consolidada na implementação do pedido e do pagamento.

O campo `amount` deverá ser representado como string decimal para preservar precisão monetária.

#### payment.rejected.v1

**Descrição:** informa que uma tentativa de pagamento foi rejeitada.

- Produtor: `payment-service`
- Consumidor: `order-service`
- Agregado: `Payment`
- aggregateId: `paymentId`

Payload:

```json
{
  "paymentId": "f44c7a8e-bc59-4d2e-bbde-f7b83dcb5001",
  "orderId": "a11b7a8e-bc59-4d2e-bbde-f7b83dcb2001",
  "amount": "129.90",
  "currency": "BRL",
  "status": "REJECTED",
  "failureCode": "PAYMENT_DECLINED"
}
```

O `failureCode` deverá representar um código interno normalizado. Mensagens brutas do provedor e dados de cartão não deverão ser publicados.

## 5. Matriz de produtores e consumidores

| Routing key | Produtor | Consumidor |
|---|---|---|
| `order.created.v1` | Order Service | Notification Service |
| `order.confirmed.v1` | Order Service | Notification Service |
| `order.cancelled.v1` | Order Service | Notification Service |
| `inventory.reserved.v1` | Inventory Service | Order Service |
| `inventory.released.v1` | Inventory Service | Order Service |
| `inventory.reservation.expired.v1` | Inventory Service | Order Service |
| `payment.approved.v1` | Payment Service | Order Service |
| `payment.rejected.v1` | Payment Service | Order Service |

A matriz representa o planejamento dos fluxos. Não significa que esses serviços já possuam integração assíncrona implementada.

## 6. Convenção de exchanges, routing keys e filas

Todos os eventos utilizarão a exchange:

`commerce.events`

Tipo:

`topic`

A routing key será formada por:

`<eventType>.v<eventVersion>`

Filas iniciais planejadas:

| Fila | Bindings |
|---|---|
| `q.order-service.inventory-events.v1` | `inventory.reserved.v1`, `inventory.released.v1`, `inventory.reservation.expired.v1` |
| `q.order-service.payment-events.v1` | `payment.approved.v1`, `payment.rejected.v1` |
| `q.notification-service.order-events.v1` | `order.created.v1`, `order.confirmed.v1`, `order.cancelled.v1` |

Cada consumidor deverá possuir sua própria fila.

A nomenclatura segue a ADR-001.

## 7. Convenções AMQP

As mensagens deverão utilizar:

| Propriedade | Valor |
|---|---|
| Content-Type | `application/json` |
| Delivery mode | Persistent (`2`) |
| Message ID | `eventId` |
| Correlation ID | `correlationId` |
| Type | `eventType` |
| Routing key | `eventType.v<eventVersion>` |

O corpo da mensagem deverá conter o envelope completo.

## 8. Política de versionamento e compatibilidade

Os contratos terão versionamento independente das versões dos microsserviços.

### Alterações compatíveis

Podem permanecer na mesma versão quando consumidores existentes continuarem funcionando:

- Adição de campos opcionais.
- Inclusão de metadados opcionais.
- Melhorias documentais sem mudança no significado dos campos.

Consumidores deverão ignorar propriedades desconhecidas que não sejam necessárias ao processamento.

### Alterações incompatíveis

Exigem uma nova versão principal:

- Remoção de campos obrigatórios.
- Renomeação de propriedades.
- Alteração do tipo de um campo.
- Mudança no significado de uma propriedade existente.
- Inclusão de um novo campo obrigatório.
- Mudanças em valores fechados de enum quando consumidores não puderem tolerar valores desconhecidos.

Exemplo:

- `order.created.v1`
- `order.created.v2`

A versão anterior deverá continuar disponível enquanto houver consumidores dependentes dela.

### Regras gerais

- Nunca reutilizar uma versão para um contrato incompatível.
- Nunca publicar payloads diferentes sob a mesma versão.
- Manter exemplos e schemas versionados.
- Validar compatibilidade antes de publicar mudanças.

## 9. Segurança e dados sensíveis

Os eventos deverão conter somente os dados necessários aos consumidores.

Não publicar:

- Senhas.
- Tokens JWT.
- Segredos de aplicação.
- PAN ou CVV de cartões.
- Credenciais de provedores.
- Dados pessoais desnecessários.
- Respostas brutas contendo informações sensíveis de provedores externos.

Identificadores UUID deverão ser utilizados para relacionar entidades sem duplicar dados de outros serviços.

## 10. Separação entre eventos e comandos

Eventos representam fatos que já ocorreram.

Exemplos:

- `inventory.reserved`
- `payment.approved`
- `order.confirmed`

Comandos representam solicitações para executar uma ação.

Exemplos conceituais:

- Solicitar reserva de estoque.
- Solicitar pagamento.
- Solicitar liberação de reserva.

Comandos não deverão ser publicados como se fossem eventos de domínio.

A definição de contratos e roteamento de comandos deverá ocorrer separadamente, respeitando a Saga orquestrada do Order Service.

## 11. Considerações para implementação

Antes de publicar eventos de reserva vinculados a pedidos, o Inventory Service deverá persistir o relacionamento com `orderId` ou contexto de correlação equivalente.

A entidade atual `InventoryReservation` não possui `orderId`. A integração futura deverá garantir que essa informação seja preservada para publicação de eventos de reserva, liberação e expiração.

Os eventos de pagamento dependem da implementação do Payment Service e da definição monetária do fluxo de pedidos.

Os publicadores deverão publicar somente após a confirmação da operação de negócio, utilizando Transactional Outbox quando implementado.

Os consumidores deverão ser idempotentes e tratar mensagens duplicadas conforme a ADR-001.

## 12. Evolução

Este catálogo será a referência central dos contratos assíncronos do CommerceFlow.

Novos eventos deverão ser adicionados neste documento e ao schema correspondente antes de sua implementação.

A implementação será dividida nas seguintes entregas:

- Issue #47: publicação de eventos.
- Issue #48: consumo, retry e DLQ.
- Issue #49: idempotência e Transactional Outbox.
- Issue #50: testes de integração assíncrona.
