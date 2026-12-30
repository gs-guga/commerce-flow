package dev.commerceflow.inventory_service.messaging;

import dev.commerceflow.inventory_service.entity.InventoryReservation;

public interface InventoryDomainEventRecorder {

    void reservationCreated(InventoryReservation reservation);

    void reservationReleased(InventoryReservation reservation);

    void reservationExpired(InventoryReservation reservation);

    static InventoryDomainEventRecorder noOp() {
        return new InventoryDomainEventRecorder() {

            @Override
            public void reservationCreated(InventoryReservation reservation) {
            }

            @Override
            public void reservationReleased(InventoryReservation reservation) {
            }

            @Override
            public void reservationExpired(InventoryReservation reservation) {
            }
        };
    }
}
