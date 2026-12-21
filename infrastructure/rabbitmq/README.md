
# RabbitMQ — CommerceFlow

## Objetivo

Disponibilizar o RabbitMQ como broker de mensagens
assíncronas compartilhado pelos microsserviços.

## Versão

RabbitMQ 4.4.2 com Management Plugin.

## Portas

| Porta | Finalidade |
|---|---|
| 5672 | Comunicação AMQP |
| 15672 | Painel de administração |

## Configuração local

Copie o arquivo de exemplo:

```powershell
Copy-Item infrastructure\rabbitmq\.env.example infrastructure\rabbitmq\.env
```

Edite o `.env` e configure uma senha local.

O arquivo `.env` não deve ser versionado.

## Inicialização

Na raiz do projeto:

```powershell
docker compose --env-file .\infrastructure\rabbitmq\.env up -d rabbitmq
```

## Painel administrativo

Acesse:

http://localhost:15672

Utilize o usuário e a senha configurados no `.env`.

## Conexão AMQP

Aplicações executadas na máquina host:

- Host: localhost
- Port: 5672
- Virtual host: commerceflow

Aplicações executadas na rede do Docker Compose:

- Host: rabbitmq
- Port: 5672
- Virtual host: commerceflow

## Verificação de saúde

```powershell
docker compose ps rabbitmq
```

```powershell
docker inspect --format='{{.State.Health.Status}}' commerce-rabbitmq
```

## Diagnóstico via CLI

Estado do broker:

```powershell
docker exec commerce-rabbitmq rabbitmq-diagnostics -q status
```

Listar filas:

```powershell
docker exec commerce-rabbitmq rabbitmqctl list_queues name messages consumers
```

Listar exchanges:

```powershell
docker exec commerce-rabbitmq rabbitmqctl list_exchanges name type durable
```

## Persistência

Os dados são armazenados no volume Docker:

`rabbitmq_data`

O volume é preservado ao parar ou recriar o container.

Evite utilizar `docker compose down -v` quando desejar
preservar os dados locais.
