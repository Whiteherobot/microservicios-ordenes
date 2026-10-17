package com.example.order;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.order.client.ProductClient.ProductDTO;
import com.example.order.client.ServiciosExternos;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class OrderResourceTest {

    @InjectMock
    ServiciosExternos externos;

    private static String orden(long producto, int cantidad) {
        return "{\"productId\":" + producto + ",\"quantity\":" + cantidad + ",\"destination\":\"Cuenca\",\"distance\":12}";
    }

    @BeforeEach
    void preparar() {
        when(externos.producto(1L)).thenReturn(new ProductDTO(1L, "Mouse inalámbrico", 25.5, 10, 0.2));
        when(externos.costoEnvio(anyDouble(), anyDouble())).thenReturn(7.6);
    }

    @Test
    void creaLaOrdenConElPesoDelProducto() {
        given().contentType(ContentType.JSON).body(orden(1, 3))
                .when().post("/orders")
                .then().statusCode(201)
                .body("subtotal", equalTo(76.5f))
                .body("shippingCost", equalTo(7.6f))
                .body("total", equalTo(84.1f))
                .body("destination", equalTo("Cuenca"))
                .body("status", equalTo("CONFIRMED"));
        // 3 unidades de 0.2 kg
        verify(externos).costoEnvio(0.2 * 3, 12.0);
        verify(externos).descontarStock(1L, 3);
    }

    @Test
    void productoInexistenteYSinStock() {
        when(externos.producto(9L)).thenThrow(new WebApplicationException(404));
        given().contentType(ContentType.JSON).body(orden(9, 1)).when().post("/orders").then().statusCode(404);

        given().contentType(ContentType.JSON).body(orden(1, 11))
                .when().post("/orders")
                .then().statusCode(409).body("error", equalTo("Stock insuficiente de Mouse inalámbrico: hay 10, se pidieron 11."));
        verify(externos, never()).descontarStock(anyLong(), anyInt());
    }

    @Test
    void siOtraOrdenSeLlevaElStockResponde409() {
        doThrow(new WebApplicationException(409)).when(externos).descontarStock(1L, 2);
        given().contentType(ContentType.JSON).body(orden(1, 2)).when().post("/orders").then().statusCode(409);
    }

    @Test
    void datosInvalidos() {
        given().contentType(ContentType.JSON).body("{\"productId\":1,\"quantity\":0,\"destination\":\"x\",\"distance\":1}")
                .when().post("/orders").then().statusCode(400);
        given().contentType(ContentType.JSON).body("{\"productId\":1,\"quantity\":1,\"destination\":\" \",\"distance\":1}")
                .when().post("/orders").then().statusCode(400);
    }

    @Test
    void servicioCaidoResponde503() {
        when(externos.costoEnvio(anyDouble(), anyDouble())).thenThrow(new CircuitBreakerOpenException("abierto"));
        given().contentType(ContentType.JSON).body(orden(1, 1)).when().post("/orders").then().statusCode(503);
        when(externos.producto(1L)).thenThrow(new ProcessingException("connection refused"));
        given().contentType(ContentType.JSON).body(orden(1, 1)).when().post("/orders").then().statusCode(503);
    }

    @Test
    void laMismaClaveDeIdempotenciaNoCreaDosOrdenes() {
        int id = given().contentType(ContentType.JSON).header("Idempotency-Key", "compra-123").body(orden(1, 1))
                .when().post("/orders").then().statusCode(201).extract().path("id");
        given().contentType(ContentType.JSON).header("Idempotency-Key", "compra-123").body(orden(1, 1))
                .when().post("/orders").then().statusCode(200).body("id", equalTo(id));
        verify(externos, times(1)).descontarStock(eq(1L), eq(1));
        given().when().get("/orders/" + id).then().statusCode(200).body("quantity", equalTo(1));
        given().when().get("/orders/99999").then().statusCode(404);
    }
}
