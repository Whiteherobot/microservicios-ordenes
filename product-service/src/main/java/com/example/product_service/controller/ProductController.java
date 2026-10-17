package com.example.product_service.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.List;
import com.example.product_service.model.Product;
import com.example.product_service.service.ProductService;

@RestController
@RequestMapping("/v1/products")
public class ProductController {

    private static final Logger logger = LoggerFactory.getLogger(ProductController.class);
    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public List<Product> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public Product getById(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product create(@RequestBody Product product) {
        logger.info("Creando producto: {}", product.getName());
        return service.create(product);
    }

    @PostMapping("/{id}/decrease-stock")
    public Product decreaseStock(@PathVariable Long id, @RequestParam int quantity) {
        logger.info("Descontando {} unidades del producto {}", quantity, id);
        return service.decreaseStock(id, quantity);
    }

    @PostMapping("/{id}/increase-stock")
    public Product increaseStock(@PathVariable Long id, @RequestParam int quantity) {
        logger.info("Devolviendo {} unidades al producto {}", quantity, id);
        return service.increaseStock(id, quantity);
    }
}
