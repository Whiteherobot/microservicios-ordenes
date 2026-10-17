package com.example.order.resource;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import com.example.order.model.Order;
import com.example.order.resource.dto.CreateOrderRequest;
import com.example.order.resource.dto.CreateOrderResponse;
import com.example.order.service.OrderService;

import java.util.List;
import java.util.Optional;

@Path("/orders")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Órdenes", description = "Creación de órdenes coordinando productos y envíos")
public class OrderResource {

    private static final Logger LOG = Logger.getLogger(OrderResource.class);

    @Inject
    OrderService orderService;

    @GET
    @Operation(summary = "Todas las órdenes, la más nueva primero")
    public List<CreateOrderResponse> getAllOrders() {
        return orderService.getAllOrders().stream().map(CreateOrderResponse::de).toList();
    }

    @GET
    @Path("/{id}")
    @Operation(summary = "Una orden")
    public Response getOrder(@PathParam("id") Long id) {
        Order order = orderService.getOrder(id);
        return order == null ? error(Response.Status.NOT_FOUND, "No existe la orden " + id + ".")
                : Response.ok(CreateOrderResponse.de(order)).build();
    }

    @POST
    @Operation(summary = "Crear una orden",
            description = "Valida el producto, calcula el envío, descuenta stock y guarda la orden. "
                    + "Con la cabecera Idempotency-Key, repetir la misma petición devuelve la orden ya creada.")
    public Response createOrder(CreateOrderRequest request, @HeaderParam("Idempotency-Key") String idempotencyKey) {
        if (request == null || request.productId == null || request.quantity <= 0) {
            return error(Response.Status.BAD_REQUEST, "Indique productId y una cantidad mayor que 0.");
        }
        if (request.distance <= 0 || request.destination == null || request.destination.isBlank()) {
            return error(Response.Status.BAD_REQUEST, "Indique el destino y una distancia mayor que 0.");
        }

        Optional<Order> repetida = orderService.buscarPorClave(idempotencyKey);
        if (repetida.isPresent()) {
            LOG.infof("Idempotency-Key %s repetida: se devuelve la orden %d", idempotencyKey, repetida.get().id);
            return Response.ok(CreateOrderResponse.de(repetida.get())).build();
        }

        try {
            Order order = orderService.createOrder(request, idempotencyKey);
            return Response.status(Response.Status.CREATED).entity(CreateOrderResponse.de(order)).build();
        } catch (OrderService.ProductNotFoundException e) {
            return error(Response.Status.NOT_FOUND, e.getMessage());
        } catch (OrderService.InsufficientStockException e) {
            return error(Response.Status.CONFLICT, e.getMessage());
        } catch (CircuitBreakerOpenException | TimeoutException | ProcessingException e) {
            LOG.warnf("Servicio externo no disponible: %s", e.toString());
            return error(Response.Status.SERVICE_UNAVAILABLE, "Un servicio externo no responde; intente de nuevo en unos segundos.");
        } catch (OrderService.OrderCreationException e) {
            return error(Response.Status.INTERNAL_SERVER_ERROR, e.getMessage());
        }
    }

    private static Response error(Response.Status estado, String mensaje) {
        return Response.status(estado).entity(new ErrorResponse(mensaje)).build();
    }

    public static class ErrorResponse {
        public String error;

        public ErrorResponse(String error) {
            this.error = error;
        }
    }
}
