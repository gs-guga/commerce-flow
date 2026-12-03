CREATE TABLE products (
                          id UUID PRIMARY KEY,
                          sku VARCHAR(50) NOT NULL UNIQUE,
                          name VARCHAR(150) NOT NULL,
                          description VARCHAR(1000),
                          price NUMERIC(19, 2) NOT NULL CHECK (price >= 0),
                          active BOOLEAN NOT NULL DEFAULT TRUE,
                          created_at TIMESTAMP NOT NULL,
                          updated_at TIMESTAMP NOT NULL
);
