package com.example.order.client;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import java.time.temporal.ChronoUnit;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/**
 * Llamadas a product-service y shipping-service con tolerancia a fallos.
 *
 * Están en un bean aparte a propósito: los interceptores de CDI (@Retry,
 * @CircuitBreaker, @Timeout) solo actúan cuando el método se llama desde otro
 * bean. Cuando estaban dentro de OrderService y se llamaban con this, no hacían
 * nada.
 *
 * Una respuesta 4xx (producto inexistente, sin stock) es una respuesta válida
 * del otro servicio: no se reintenta ni cuenta como falla del circuito.
 */
@ApplicationScoped
public class ServiciosExternos {

    @Inject
    @RestClient
    ProductClient productClient;

    @Inject
    @RestClient
    ShippingClient shippingClient;

    @Retry(maxRetries = 2, delay = 100, delayUnit = ChronoUnit.MILLIS, abortOn = WebApplicationException.class)
    @CircuitBreaker(requestVolumeThreshold = 5, failureRatio = 0.5, delay = 5, delayUnit = ChronoUnit.SECONDS,
            skipOn = WebApplicationException.class)
    @Timeout(value = 3, unit = ChronoUnit.SECONDS)
    public ProductClient.ProductDTO producto(Long id) {
        return productClient.getProduct(id);
    }

    @Retry(maxRetries = 2, delay = 100, delayUnit = ChronoUnit.MILLIS, abortOn = WebApplicationException.class)
    @CircuitBreaker(requestVolumeThreshold = 5, failureRatio = 0.5, delay = 5, delayUnit = ChronoUnit.SECONDS,
            skipOn = WebApplicationException.class)
    @Timeout(value = 3, unit = ChronoUnit.SECONDS)
    public double costoEnvio(double pesoKg, double distanciaKm) {
        return shippingClient.calculateShipping(new ShippingClient.ShippingRequest(pesoKg, distanciaKm)).cost;
    }

    /**
     * Sin @Retry: descontar no es idempotente. Si la respuesta se pierde después de
     * que product-service descontó, un reintento descontaría dos veces.
     */
    @CircuitBreaker(requestVolumeThreshold = 5, failureRatio = 0.5, delay = 5, delayUnit = ChronoUnit.SECONDS,
            skipOn = WebApplicationException.class)
    @Timeout(value = 5, unit = ChronoUnit.SECONDS)
    public void descontarStock(Long id, int cantidad) {
        productClient.decreaseStock(id, cantidad);
    }

    /** Compensación: devuelve el stock si la orden no se pudo guardar. */
    @Retry(maxRetries = 3, delay = 200, delayUnit = ChronoUnit.MILLIS, abortOn = WebApplicationException.class)
    @Timeout(value = 5, unit = ChronoUnit.SECONDS)
    public void devolverStock(Long id, int cantidad) {
        productClient.increaseStock(id, cantidad);
    }
}
