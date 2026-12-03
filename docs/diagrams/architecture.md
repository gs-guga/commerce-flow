
flowchart TB
Client["Cliente / Frontend"]

    Gateway["API Gateway"]

    Identity["Identity Service"]
    Catalog["Catalog Service"]
    Inventory["Inventory Service"]
    Cart["Cart Service"]
    Order["Order Service"]
    Payment["Payment Service"]
    Notification["Notification Service"]

    RabbitMQ[("RabbitMQ")]

    DBIdentity[("Identity DB")]
    DBCatalog[("Catalog DB")]
    DBInventory[("Inventory DB")]
    DBCart[("Cart DB")]
    DBOrder[("Order DB")]
    DBPayment[("Payment DB")]

    Client --> Gateway

    Gateway --> Identity
    Gateway --> Catalog
    Gateway --> Inventory
    Gateway --> Cart
    Gateway --> Order

    Identity --- DBIdentity
    Catalog --- DBCatalog
    Inventory --- DBInventory
    Cart --- DBCart
    Order --- DBOrder
    Payment --- DBPayment

    Order <--> RabbitMQ
    Inventory <--> RabbitMQ
    Payment <--> RabbitMQ
    Notification <--> RabbitMQ

    classDef existing fill:#166534,color:#fff,stroke:#15803d
    classDef planned fill:#334155,color:#fff,stroke:#64748b

    class Gateway,Catalog existing
    class Identity,Inventory,Cart,Order,Payment,Notification,RabbitMQ planned
