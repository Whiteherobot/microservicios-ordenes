package com.example.product_service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.product_service.model.Product;
import com.example.product_service.repository.ProductRepository;
import com.example.product_service.service.ProductService;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ProductApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ProductRepository repository;

    @Autowired
    ProductService service;

    private Long mouse;

    @BeforeEach
    void preparar() {
        repository.deleteAll();
        Product p = new Product();
        p.setName("Mouse inalámbrico");
        p.setPrice(25.5);
        p.setStock(10);
        p.setWeight(0.2);
        mouse = repository.save(p).getId();
    }

    @Test
    void creaYBuscaUnProducto() throws Exception {
        mvc.perform(post("/v1/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" Teclado \",\"price\":60,\"stock\":5,\"weight\":0.9}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Teclado"));
        mvc.perform(get("/v1/products/" + mouse)).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(10));
    }

    @Test
    void erroresConSuCodigo() throws Exception {
        mvc.perform(post("/v1/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cable\",\"price\":0,\"stock\":1,\"weight\":0.1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("El precio tiene que ser mayor que 0."));
        mvc.perform(get("/v1/products/999")).andExpect(status().isNotFound());
        mvc.perform(post("/v1/products/999/decrease-stock?quantity=1")).andExpect(status().isNotFound());
        mvc.perform(post("/v1/products/" + mouse + "/decrease-stock?quantity=11")).andExpect(status().isConflict());
    }

    @Test
    void noAceptaCantidadesNegativas() throws Exception {
        // Antes, descontar -5 sumaba 5 al stock.
        mvc.perform(post("/v1/products/" + mouse + "/decrease-stock?quantity=-5")).andExpect(status().isBadRequest());
        mvc.perform(post("/v1/products/" + mouse + "/increase-stock?quantity=0")).andExpect(status().isBadRequest());
        assertThat(repository.findById(mouse).orElseThrow().getStock()).isEqualTo(10);
    }

    @Test
    void descuentaYDevuelveStock() throws Exception {
        mvc.perform(post("/v1/products/" + mouse + "/decrease-stock?quantity=4"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(6));
        mvc.perform(post("/v1/products/" + mouse + "/increase-stock?quantity=2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(8));
    }

    @Test
    void pedidosSimultaneosNoDejanStockNegativo() throws Exception {
        ExecutorService hilos = Executors.newFixedThreadPool(8);
        List<Future<Boolean>> resultados = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            resultados.add(hilos.submit(() -> {
                try {
                    service.decreaseStock(mouse, 1);
                    return true;
                } catch (RuntimeException e) {
                    return false;
                }
            }));
        }
        int exitos = 0;
        for (Future<Boolean> r : resultados) {
            if (r.get()) exitos++;
        }
        hilos.shutdown();
        assertThat(exitos).isEqualTo(10);
        assertThat(repository.findById(mouse).orElseThrow().getStock()).isZero();
    }
}
