package com.example.product_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.example.product_service.model.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * Descuenta en una sola sentencia y solo si alcanza el stock: dos órdenes
     * simultáneas no pueden dejarlo negativo. Devuelve las filas afectadas.
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Product p SET p.stock = p.stock - :cantidad WHERE p.id = :id AND p.stock >= :cantidad")
    int descontarStock(@Param("id") Long id, @Param("cantidad") int cantidad);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Product p SET p.stock = p.stock + :cantidad WHERE p.id = :id")
    int devolverStock(@Param("id") Long id, @Param("cantidad") int cantidad);
}
