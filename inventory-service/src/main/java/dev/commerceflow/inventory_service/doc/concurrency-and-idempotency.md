# Inventory Concurrency and Idempotency

## Concurrency strategy

Inventory uses pessimistic locking for operations that change stock.

The repository loads inventory items using PESSIMISTIC_WRITE.
This obtains a database row lock for the product until the transaction
completes.

All stock-changing operations must lock the inventory item before
reading available quantities and applying changes.

The following operations use this strategy:

- Inventory movements
- Reservation creation
- Reservation release

InventoryItem and InventoryReservation also use JPA @Version.
Optimistic versioning acts as an additional consistency safeguard.

Database updates and their corresponding movement or reservation records
are persisted inside the same transaction.

## Lock ordering

Stock operations lock the inventory item before changing its quantities.

Reservation release first locks the reservation to guarantee that the
same reservation cannot be released twice, then locks its inventory item.

## Idempotency

Movement creation and reservation creation require the Idempotency-Key
HTTP header.

Keys are persisted in PostgreSQL and are scoped by product and operation.

Reusing the same key with the same payload returns the previously
created resource without applying the stock change again.

Reusing the same key with a different payload returns HTTP 409 Conflict.

Clients must reuse the original key when retrying the same logical
operation. A new key represents a new operation.

Reservation release is naturally idempotent: a reservation already
marked RELEASED does not change the inventory balance again.

## Conflict handling

Insufficient available inventory returns HTTP 409 Conflict.

Idempotency key reuse with a different payload returns HTTP 409 Conflict.

Optimistic or pessimistic concurrency failures are translated to
HTTP 409 Conflict. Clients may retry using the same idempotency key.