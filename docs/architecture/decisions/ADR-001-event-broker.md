# ADR-001 — Adoção do RabbitMQ para mensageria

- **Status:** Accepted
- **Data:** 2026-12-21
- **Decisão:** RabbitMQ como broker oficial do CommerceFlow.

## 1. Contexto

O CommerceFlow utiliza arquitetura de microsserviços, com bancos de dados independentes e comunicação síncrona via HTTP.

À medida que novos serviços são implementados, será necessário estabelecer comunicação assíncrona para desacoplar operações e permitir processamento independente entre os domínios.

Os principais fluxos previstos são:

- Criação e atualização de pedidos.
- Reserva e liberação de estoque.
- Processamento de pagamentos.
- Envio de notificações.
- Comunicação entre Order, Inventory, Payment e Notification Services.

## 2. Decisão arquitetural

Adotar **RabbitMQ** como broker oficial de mensagens assíncronas do CommerceFlow.

O RabbitMQ será responsável pelo roteamento e pela distribuição de eventos entre os microsserviços.

A comunicação síncrona continuará utilizando HTTP/REST quando uma resposta imediata for necessária.

O Kafka foi considerado como alternativa, mas não será utilizado nesta arquitetura. O foco atual do CommerceFlow está no processamento de mensagens entre serviços, roteamento por filas e confiabilidade de operações transacionais, sem necessidade imediata de uma plataforma de event streaming.

## 3. Topologia do RabbitMQ

Será utilizada uma arquitetura baseada em exchanges, queues e bindings.

### 3.1 Exchange principal

Nome:

`commerce.events`

Tipo:

`topic`

Configurações:
- Durável.
- Não exclusiva.
- Não auto-delete.

A exchange receberá os eventos publicados pelos serviços e utilizará routing keys para direcioná-los às filas dos consumidores.

### 3.2 Exchange de Dead Letter

Nome:

`commerce.events.dlx`

Tipo:

`topic`

Será responsável pelo roteamento de mensagens que não puderem ser processadas após as tentativas permitidas ou que apresentarem falhas permanentes.

### 3.3 Filas

Cada consumidor terá sua própria fila, permitindo que diferentes microsserviços recebam e processem eventos de forma independente.

Convenção:

`q.<consumer-service>.<event-family>.v<major-version>`

Exemplos:

- `q.order-service.inventory-events.v1`
- `q.payment-service.order-events.v1`
- `q.notification-service.order-events.v1`

As filas deverão ser duráveis. Filas quorum serão adotadas nos fluxos que exigirem maior confiabilidade e transferência de mensagens mortas com garantia at-least-once.

### 3.4 Dead Letter Queues

As filas de mensagens mortas seguirão a convenção:

`q.dlq.<consumer-service>.<event-family>.v<major-version>`

Exemplos:

- `q.dlq.payment-service.order-events.v1`
- `q.dlq.notification-service.order-events.v1`

As mensagens deverão manter o conteúdo original e os metadados necessários para investigação e reprocessamento.

## 4. Convenção de eventos

As routing keys seguirão o padrão:

`<aggregate>.<event-name>.v<major-version>`

Exemplos:

- `order.created.v1`
- `order.cancelled.v1`
- `inventory.reserved.v1`
- `inventory.released.v1`
- `payment.approved.v1`
- `payment.rejected.v1`

Os nomes deverão representar acontecimentos de negócio já confirmados, e não comandos ou solicitações.

## 5. Contrato padrão das mensagens

Todo evento deverá possuir um envelope comum.

Campos obrigatórios:

| Campo | Responsabilidade |
|---|---|
| `eventId` | Identificador único do evento |
| `eventType` | Nome do tipo de evento |
| `eventVersion` | Versão do contrato |
| `occurredAt` | Data e hora da ocorrência em UTC |
| `producer` | Serviço responsável pela publicação |
| `aggregateType` | Tipo da entidade de negócio |
| `aggregateId` | Identificador da entidade |
| `aggregateVersion` | Versão sequencial da entidade |
| `correlationId` | Identificador de correlação da operação |
| `causationId` | Identificador do evento ou comando causador |
| `payload` | Dados específicos do evento |

Não deverão ser publicados tokens JWT, senhas, credenciais ou dados sensíveis desnecessários.

## 6. Garantias de entrega e publicação

O CommerceFlow adotará semântica de entrega **at-least-once**.

Isso significa que uma mensagem poderá ser entregue mais de uma vez, exigindo consumidores idempotentes.

### 6.1 Publisher Confirms

Os produtores deverão utilizar publisher confirms para verificar se o broker confirmou o recebimento da publicação.

Publicações não roteadas deverão ser identificadas por meio do mecanismo de publicação mandatory e do tratamento de mensagens retornadas.

A confirmação do broker não significa que o consumidor já processou o evento.

### 6.2 Mensagens persistentes

Os produtores deverão publicar mensagens persistentes em exchanges e filas duráveis.

Filas quorum serão utilizadas nos fluxos críticos em que a durabilidade e a disponibilidade das mensagens forem requisitos importantes.

### 6.3 Consumer Acknowledgements

Os consumidores deverão utilizar manual acknowledgement.

A mensagem somente deverá ser confirmada após a conclusão da operação de negócio e o commit da transação local.

Em caso de falha, a mensagem deverá seguir a estratégia de retry ou encaminhamento para DLQ.

## 7. Estratégia de retry e DLQ

Falhas temporárias poderão ser reprocessadas automaticamente.

Política inicial:

1. Primeira tentativa adicional: após 5 segundos.
2. Segunda tentativa adicional: após 30 segundos.
3. Terceira tentativa adicional: após 2 minutos.

Após esgotar as tentativas, a mensagem deverá ser encaminhada à Dead Letter Queue.

Falhas permanentes, como mensagens inválidas ou contratos incompatíveis, não deverão entrar em ciclos de retry.

O mecanismo de atraso poderá utilizar filas com TTL e Dead Letter Exchange ou o recurso de delayed retry das filas quorum, conforme a versão e a configuração do RabbitMQ adotadas.

Para fluxos críticos, a transferência para DLQ deverá utilizar dead-lettering at-least-once em filas quorum, com a configuração necessária de `dead-letter-strategy` e `overflow`.

O reprocessamento de mensagens da DLQ deverá ser controlado, registrado e realizado após análise da causa da falha.

## 8. Idempotência dos consumidores

Todos os consumidores deverão ser preparados para receber o mesmo evento mais de uma vez.

O campo `eventId` será utilizado como identificador de deduplicação.

Cada consumidor deverá manter registro dos eventos processados, garantindo unicidade por consumidor e identificador do evento.

A verificação de duplicidade e a operação de negócio deverão ser realizadas de maneira transacional.

## 9. Ordenação dos eventos

O CommerceFlow não garantirá ordenação global entre todos os eventos.

Eventos relacionados à mesma entidade deverão transportar `aggregateId` e `aggregateVersion`.

Quando a ordem for relevante para a consistência do domínio, o consumidor deverá validar a sequência das versões e utilizar processamento serial por entidade ou mecanismo equivalente.

Não deverá ser assumido que mensagens enviadas por consumidores paralelos ou encaminhadas por retry chegarão sempre na ordem original.

## 10. Transactional Outbox

Os serviços produtores deverão utilizar o padrão Transactional Outbox para publicar eventos relacionados a alterações persistidas.

A alteração de negócio e o registro do evento na tabela outbox deverão ocorrer dentro da mesma transação local.

Um processo independente será responsável por:

1. Consultar eventos pendentes na outbox.
2. Publicar os eventos no RabbitMQ.
3. Aguardar a confirmação do broker.
4. Marcar os eventos como publicados.

Caso ocorra uma falha após a publicação e antes da atualização da outbox, o evento poderá ser publicado novamente.

Os consumidores deverão tratar essa possibilidade por meio de idempotência.

## 11. Versionamento e compatibilidade

Os contratos serão versionados independentemente das versões das aplicações.

Alterações compatíveis, como inclusão de campos opcionais, deverão preservar o funcionamento dos consumidores existentes.

Alterações incompatíveis deverão gerar uma nova versão principal do evento, utilizando uma nova routing key.

Exemplo:

- `order.created.v1`
- `order.created.v2`

As versões anteriores não deverão ser modificadas de maneira incompatível enquanto existirem consumidores que dependam delas.

## 12. Consequências da decisão

Benefícios esperados:

- Redução do acoplamento entre microsserviços.
- Processamento assíncrono independente.
- Roteamento flexível de eventos.
- Tratamento padronizado de falhas.
- Maior confiabilidade na integração entre domínios.
- Base para implementação de Saga e Transactional Outbox.

Responsabilidades adicionais:

- Operação e monitoramento do broker.
- Implementação de consumidores idempotentes.
- Controle de mensagens duplicadas.
- Tratamento de eventos fora de ordem.
- Monitoramento e reprocessamento de DLQs.

## 13. Referências técnicas

- RabbitMQ Exchanges: https://www.rabbitmq.com/docs/exchanges
- Publisher Confirms e Consumer Acknowledgements: https://www.rabbitmq.com/docs/confirms
- Dead Letter Exchanges: https://www.rabbitmq.com/docs/dlx
- Quorum Queues: https://www.rabbitmq.com/docs/quorum-queues
- Message TTL: https://www.rabbitmq.com/docs/ttl