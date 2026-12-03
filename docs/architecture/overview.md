# CommerceFlow — Architecture Overview

## 1. Visão geral

CommerceFlow é uma plataforma de e-commerce desenvolvida com arquitetura de microserviços, utilizando Java e Spring Boot.

O objetivo é construir uma aplicação distribuída, escalável e resiliente, simulando desafios encontrados em sistemas reais de comércio eletrônico.

## 2. Arquitetura

O sistema será organizado em microserviços independentes, cada um responsável por um domínio específico do negócio.

### Microserviços

| Serviço | Responsabilidade |
|---|---|
| API Gateway | Ponto de entrada e roteamento das requisições |
| Identity Service | Cadastro, autenticação e autorização de usuários |
| Catalog Service | Produtos, categorias e preços |
| Inventory Service | Controle e reserva de estoque |
| Cart Service | Gerenciamento do carrinho de compras |
| Order Service | Criação e gerenciamento de pedidos |
| Payment Service | Processamento simulado de pagamentos |
| Notification Service | Envio de notificações |

## 3. Tecnologias

- Java 21
- Spring Boot
- Spring Cloud Gateway
- Spring Security
- Spring Data JPA
- PostgreSQL
- Redis
- RabbitMQ
- Flyway
- Docker e Docker Compose
- JUnit 5 e Mockito
- Testcontainers
- GitHub Actions
- Prometheus e Grafana
- OpenTelemetry

## 4. Estratégia de persistência

Será adotado o padrão Database per Service.

Cada microserviço terá seu próprio banco de dados e será responsável exclusivamente pelos seus dados.

Um serviço não poderá acessar diretamente as tabelas ou o banco de outro serviço.

## 5. Comunicação entre serviços

A arquitetura utilizará dois modelos de comunicação:

### Comunicação síncrona

HTTP/REST será utilizado quando uma resposta imediata for necessária.

### Comunicação assíncrona

RabbitMQ será utilizado para troca de eventos entre os microserviços, reduzindo o acoplamento entre eles.

## 6. Processamento de pedidos

O Order Service será responsável por coordenar o fluxo de criação de pedidos utilizando o padrão Saga orquestrada.

Fluxo previsto:

1. Cliente solicita a criação de um pedido.
2. Order Service registra o pedido como PROCESSING.
3. Inventory Service recebe uma solicitação de reserva de estoque.
4. Payment Service recebe uma solicitação de pagamento.
5. Order Service confirma ou rejeita o pedido.
6. Notification Service comunica o resultado ao cliente.

Em caso de falha, serão executadas ações compensatórias para manter a consistência do negócio.

## 7. Resiliência e confiabilidade

O projeto implementará gradualmente:

- Transactional Outbox
- Idempotência
- Retry com backoff
- Circuit Breaker
- Timeout
- Dead Letter Queue
- Correlation ID
- Tratamento centralizado de erros

## 8. Observabilidade

A aplicação contará com:

- Logs estruturados
- Métricas com Micrometer e Prometheus
- Dashboards no Grafana
- Rastreamento distribuído com OpenTelemetry

## 9. Infraestrutura e entrega

Todos os serviços e dependências serão preparados para execução em containers Docker.

O projeto contará com pipelines de CI/CD utilizando GitHub Actions, testes automatizados e documentação técnica.

## 10. Princípios arquiteturais

- Responsabilidade única por serviço.
- Baixo acoplamento.
- Alta coesão.
- Independência de persistência.
- Comunicação orientada a contratos.
- Testabilidade.
- Segurança.
- Escalabilidade.
- Resiliência.