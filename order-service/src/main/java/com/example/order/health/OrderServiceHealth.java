package com.example.order.health;

import org.eclipse.microprofile.health.Readiness;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

/** Listo cuando responde la base de órdenes. */
@ApplicationScoped
@Readiness
public class OrderServiceHealth implements HealthCheck {

    @Inject
    EntityManager em;

    @Override
    public HealthCheckResponse call() {
        try {
            em.createNativeQuery("SELECT 1").getSingleResult();
            return HealthCheckResponse.up("base de órdenes");
        } catch (RuntimeException e) {
            return HealthCheckResponse.down("base de órdenes");
        }
    }
}
