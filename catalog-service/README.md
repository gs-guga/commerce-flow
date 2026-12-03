# CommerceFlow — Catalog Service

Microservice responsible for product catalog management in the CommerceFlow e-commerce platform.

The Catalog Service provides RESTful endpoints for creating, retrieving, updating, and deleting products, using PostgreSQL for persistent storage.

## Technologies

- Java 21
- Spring Boot 4.2.0
- Spring Web MVC
- Spring Data JPA
- PostgreSQL 17
- Flyway
- Jakarta Bean Validation
- Lombok
- Springdoc OpenAPI
- JUnit 5 and Mockito
- Maven

## Features

- Product creation, retrieval, update, and deletion.
- UUID-based product identification.
- SKU uniqueness validation.
- Request data validation.
- Pagination and sorting.
- Global exception handling.
- Standardized error responses using Problem Details.
- Database schema versioning with Flyway.
- Automated unit and integration tests.
- API documentation with OpenAPI and Swagger UI.

## Architecture

The Catalog Service is part of the CommerceFlow microservices architecture.

It communicates with the API Gateway through HTTP requests and manages its own PostgreSQL database.

```text
Client
  |
  v
API Gateway
  |
  v
Catalog Service
  |
  v
PostgreSQL
```

**Default port:** `8081`

## Environment Configuration

The service requires a PostgreSQL database.

Create a `.env` file in the `catalog-service` directory:

```properties
POSTGRES_DB=commerce_catalog
POSTGRES_USER=commerce_user
POSTGRES_PASSWORD=your_password
POSTGRES_PORT=5433
```

The application loads these variables through its Spring configuration.

An `.env.example` file is provided as a reference.

**Important:** Never commit your `.env` file or expose database credentials in the repository.

## Running the Application

### Prerequisites

- Java 21
- Docker Desktop
- PostgreSQL 17, or a running PostgreSQL Docker container
- Maven Wrapper

### Start PostgreSQL

If using Docker, you can start the existing container:

```bash
docker start commerce-catalog-db
```

### Run the application

From the `catalog-service` directory, execute:

**Windows:**

```powershell
.\mvnw.cmd spring-boot:run
```

The application will be available at:

```text
http://localhost:8081
```

## API Endpoints

Base path: `/api/products`

| Method | Endpoint | Description | Success |
|---|---|---|---|
| POST | `/api/products` | Create a product | 201 |
| GET | `/api/products` | List products | 200 |
| GET | `/api/products/{id}` | Retrieve a product | 200 |
| PUT | `/api/products/{id}` | Update a product | 200 |
| DELETE | `/api/products/{id}` | Delete a product | 204 |

### Create Product

**POST** `/api/products`

Request:

```json
{
  "sku": "MOUSE-GAMER-001",
  "name": "Gaming Mouse RGB",
  "description": "Gaming mouse with RGB lighting",
  "price": 219.90
}
```

### List Products

**GET** `/api/products`

Supports pagination and sorting.

Example:

```text
GET /api/products?page=0&size=10&sort=name,asc
```

### Retrieve Product

**GET** `/api/products/{id}`

Example:

```text
GET /api/products/9b16c1b7-e69c-4ee9-ac4b-2420ce8e4f48
```

### Update Product

**PUT** `/api/products/{id}`

Request:

```json
{
  "sku": "MOUSE-GAMER-001",
  "name": "Gaming Mouse RGB Premium",
  "description": "Gaming mouse with high-precision sensor",
  "price": 259.90
}
```

### Delete Product

**DELETE** `/api/products/{id}`

Returns `204 No Content` when successful.

## Error Handling

The service uses a global exception handler to provide consistent API error responses.

Main HTTP status codes:

| Status | Description |
|---|---|
| 400 | Invalid request data |
| 404 | Product not found |
| 409 | SKU conflict or data integrity violation |

Error responses follow the Problem Details format.

## API Documentation

Swagger UI:

```text
http://localhost:8081/swagger-ui/index.html
```

OpenAPI specification:

```text
http://localhost:8081/v3/api-docs
```

## Running Tests

Execute the automated test suite:

**Windows:**

```powershell
.\mvnw.cmd clean test
```

To run the full Maven verification:

```powershell
.\mvnw.cmd clean verify
```

## Project Status

Catalog Service v1 is under development.

Current implementation includes complete CRUD operations, database persistence, validation, exception handling, automated tests, and API Gateway integration.

---

Part of the **CommerceFlow** microservices e-commerce platform.

## Execução com Docker Compose

O projeto também pode ser executado utilizando Docker Compose, que inicializa o Catalog Service e seu banco de dados PostgreSQL.

Na raiz do repositório, execute:

```bash
docker compose up --build -d
```

Para verificar os containers:

```bash
docker compose ps
```

### Serviços disponíveis

- Catalog Service: `http://localhost:8081`
- API Gateway: `http://localhost:8080`
- PostgreSQL: porta `5434` no host

O PostgreSQL utiliza um volume persistente para preservar os dados entre reinicializações dos containers.

Para interromper os serviços:

```bash
docker compose down
```

**Observação:** o arquivo `.env` contém configurações locais e não deve ser versionado. Utilize `.env.example` como referência para configurar o ambiente.