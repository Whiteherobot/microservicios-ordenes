package com.example.order.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import org.jboss.logging.Logger;

import com.example.order.client.ProductClient;
import com.example.order.client.ServiciosExternos;
import com.example.order.model.Order;
import com.example.order.resource.dto.CreateOrderRequest;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class OrderService {

    private static final Logger LOG = Logger.getLogger(OrderService.class);

    @Inject
    EntityManager em;

    @Inject
    ServiciosExternos externos;

    /** Orden ya creada con esa clave de idempotencia, si la hay. */
    public Optional<Order> buscarPorClave(String clave) {
        if (clave == null || clave.isBlank()) {
            return Optional.empty();
        }
        return em.createQuery("SELECT o FROM Order o WHERE o.idempotencyKey = :clave", Order.class)
                .setParameter("clave", clave)
                .getResultStream()
                .findFirst();
    }

    /**
     * Crea la orden:
     * 1. Busca el producto (404 si no existe, 409 si no alcanza el stock).
     * 2. Calcula el envío con el peso del producto por la cantidad.
     * 3. Descuenta el stock (product-service lo hace de forma atómica).
     * 4. Guarda la orden; si falla, devuelve el stock (compensación).
     */
    @Transactional
    public Order createOrder(CreateOrderRequest request, String idempotencyKey) {
        ProductClient.ProductDTO product = buscarProducto(request.productId);
        if (product.stock < request.quantity) {
            throw new InsufficientStockException(
                    "Stock insuficiente de " + product.name + ": hay " + product.stock + ", se pidieron " + request.quantity + ".");
        }

        double peso = (product.weight == null ? 1.0 : product.weight) * request.quantity;
        double shippingCost = externos.costoEnvio(peso, request.distance);

        try {
            externos.descontarStock(request.productId, request.quantity);
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 409) {
                // Otra orden se llevó el stock entre la consulta y el descuento.
                throw new InsufficientStockException("Stock insuficiente de " + product.name + ".");
            }
            throw new OrderCreationException("product-service respondió " + e.getResponse().getStatus() + " al descontar stock.");
        }

        Order order = new Order(request.productId, request.quantity, request.destination.trim(),
                Math.round(product.price * request.quantity * 100) / 100.0, shippingCost);
        order.status = Order.OrderStatus.CONFIRMED;
        order.idempotencyKey = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey;

        try {
            em.persist(order);
            em.flush();
        } catch (RuntimeException e) {
            LOG.errorf("No se pudo guardar la orden, se devuelve el stock: %s", e.getMessage());
            try {
                externos.devolverStock(request.productId, request.quantity);
            } catch (RuntimeException rollback) {
                LOG.errorf("No se pudo devolver el stock del producto %d: %s", request.productId, rollback.getMessage());
            }
            throw new OrderCreationException("No se pudo guardar la orden.");
        }
        LOG.infof("Orden %d creada: %d x %s, total %.2f", order.id, order.quantity, product.name,
                order.totalPrice + order.shippingCost);
        return order;
    }

    private ProductClient.ProductDTO buscarProducto(Long id) {
        try {
            return externos.producto(id);
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 404) {
                throw new ProductNotFoundException("No existe el producto " + id + ".");
            }
            throw e;
        }
    }

    public Order getOrder(Long id) {
        return em.find(Order.class, id);
    }

    public List<Order> getAllOrders() {
        return em.createQuery("SELECT o FROM Order o ORDER BY o.id DESC", Order.class).getResultList();
    }

    public static class ProductNotFoundException extends RuntimeException {
        public ProductNotFoundException(String message) {
            super(message);
        }
    }

    public static class InsufficientStockException extends RuntimeException {
        public InsufficientStockException(String message) {
            super(message);
        }
    }

    public static class OrderCreationException extends RuntimeException {
        public OrderCreationException(String message) {
            super(message);
        }
    }
}
