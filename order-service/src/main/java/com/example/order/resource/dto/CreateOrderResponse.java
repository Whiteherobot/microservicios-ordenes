package com.example.order.resource.dto;

import com.example.order.model.Order;

public class CreateOrderResponse {

    public Long id;
    public Long productId;
    public int quantity;
    public String destination;
    public double subtotal;
    public double shippingCost;
    public double total;
    public String status;

    public static CreateOrderResponse de(Order order) {
        CreateOrderResponse r = new CreateOrderResponse();
        r.id = order.id;
        r.productId = order.productId;
        r.quantity = order.quantity;
        r.destination = order.destination;
        r.subtotal = order.totalPrice;
        r.shippingCost = order.shippingCost;
        r.total = Math.round((order.totalPrice + order.shippingCost) * 100) / 100.0;
        r.status = order.status.name();
        return r;
    }
}
