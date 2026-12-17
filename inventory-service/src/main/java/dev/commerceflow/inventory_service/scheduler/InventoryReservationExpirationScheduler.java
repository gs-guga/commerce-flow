
package dev.commerceflow.inventory_service.scheduler;

import dev.commerceflow.inventory_service.service.InventoryReservationExpirationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public class InventoryReservationExpirationScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(
                    InventoryReservationExpirationScheduler.class
            );

    private final InventoryReservationExpirationService expirationService;

    @Value("${inventory.reservations.expiration.batch-size:100}")
    private int batchSize;

    public InventoryReservationExpirationScheduler(
            InventoryReservationExpirationService expirationService
    ) {
        this.expirationService = expirationService;
    }

    @Scheduled(
            fixedDelayString =
                    "${inventory.reservations.expiration.fixed-delay-ms:30000}"
    )
    public void expireReservations() {
        expireDueReservations();
    }

    public int expireDueReservations() {
        Instant now = Instant.now();

        List<UUID> reservationIds =
                expirationService.findExpiredReservationIds(now, batchSize);

        int expiredCount = 0;

        for (UUID reservationId : reservationIds) {
            try {
                boolean expired = expirationService.expireReservation(
                        reservationId,
                        now
                );

                if (expired) {
                    expiredCount++;
                }

            } catch (RuntimeException exception) {
                log.error(
                        "Failed to expire inventory reservation {}",
                        reservationId,
                        exception
                );
            }
        }

        if (expiredCount > 0) {
            log.info(
                    "Successfully expired {} inventory reservations",
                    expiredCount
            );
        }

        return expiredCount;
    }
}
