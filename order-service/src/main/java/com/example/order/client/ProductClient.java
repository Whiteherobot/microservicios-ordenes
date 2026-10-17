package com.example.order.client;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@Path("/v1/products")
@RegisterRestClient(configKey = "product-api")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface ProductClient {

    @GET
    @Path("/{id}")
    ProductDTO getProduct(@PathParam("id") Long id);

    @POST
    @Path("/{id}/decrease-stock")
    ProductDTO decreaseStock(@PathParam("id") Long id, @QueryParam("quantity") int quantity);

    @POST
    @Path("/{id}/increase-stock")
    ProductDTO increaseStock(@PathParam("id") Long id, @QueryParam("quantity") int quantity);

    class ProductDTO {
        public Long id;
        public String name;
        public Double price;
        public Integer stock;
        public Double weight;

        public ProductDTO() {}

        public ProductDTO(Long id, String name, Double price, Integer stock, Double weight) {
            this.id = id;
            this.name = name;
            this.price = price;
            this.stock = stock;
            this.weight = weight;
        }
    }
}
