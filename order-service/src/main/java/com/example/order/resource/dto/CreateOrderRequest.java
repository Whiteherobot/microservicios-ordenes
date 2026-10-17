package com.example.order.resource.dto;

public class CreateOrderRequest {

    public Long productId;
    public int quantity;
    /** Dirección o ciudad de entrega. */
    public String destination;
    /** Distancia hasta el destino, en km; el peso sale del producto. */
    public double distance;
}
