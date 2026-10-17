package com.example.product_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import com.example.product_service.exception.ProductoNoEncontradoException;
import com.example.product_service.exception.StockInsuficienteException;
import com.example.product_service.model.Product;
import com.example.product_service.repository.ProductRepository;

@Service
public class ProductService {

    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    public List<Product> findAll() {
        return repository.findAll();
    }

    public Product findById(Long id) {
        return repository.findById(id).orElseThrow(() -> new ProductoNoEncontradoException(id));
    }

    public Product create(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Falta el producto.");
        }
        if (product.getName() == null || product.getName().isBlank()) {
            throw new IllegalArgumentException("El nombre es obligatorio.");
        }
        if (product.getPrice() == null || product.getPrice() <= 0) {
            throw new IllegalArgumentException("El precio tiene que ser mayor que 0.");
        }
        if (product.getStock() == null || product.getStock() < 0) {
            throw new IllegalArgumentException("El stock no puede ser negativo.");
        }
        if (product.getWeight() == null || product.getWeight() <= 0) {
            throw new IllegalArgumentException("El peso tiene que ser mayor que 0.");
        }
        product.setId(null);
        product.setName(product.getName().trim());
        return repository.save(product);
    }

    /** Descuenta stock de forma atómica; falla si no alcanza. */
    @Transactional
    public Product decreaseStock(Long id, int quantity) {
        validarCantidad(quantity);
        if (repository.descontarStock(id, quantity) == 0) {
            Product p = findById(id);
            throw new StockInsuficienteException(
                    "Stock insuficiente de " + p.getName() + ": hay " + p.getStock() + ", se pidieron " + quantity + ".");
        }
        return findById(id);
    }

    /** Devuelve stock (por ejemplo, cuando una orden no se pudo guardar). */
    @Transactional
    public Product increaseStock(Long id, int quantity) {
        validarCantidad(quantity);
        if (repository.devolverStock(id, quantity) == 0) {
            throw new ProductoNoEncontradoException(id);
        }
        return findById(id);
    }

    private static void validarCantidad(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("La cantidad tiene que ser mayor que 0.");
        }
    }
}
