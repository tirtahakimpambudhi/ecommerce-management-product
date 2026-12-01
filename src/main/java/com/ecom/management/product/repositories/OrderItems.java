package com.ecom.management.product.repositories;

import java.time.Instant;
import java.util.List;

import com.ecom.management.product.database.Database;
import com.ecom.management.product.models.OrderItem;

/**
 * Repository read-only untuk snapshot item yang tersimpan pada setiap order.
 */
public class OrderItems {
    private int id;
    public int orderId;
    public int productId;
    public String productSku = "";
    public String productName = "";
    public long unitPrice;
    public int qty;
    public long subtotal;
    public String createdAt;

    public OrderItems() {
    }

    public OrderItems(int productId, String productSku, String productName, long unitPrice, int qty) {
        this.productId = productId;
        this.productSku = productSku;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.qty = qty;
        this.subtotal = unitPrice * qty;
    }

    public OrderItems(int id, int orderId, int productId, String productSku, String productName,
            long unitPrice, int qty, long subtotal, String createdAt) {
        this.id = id;
        this.orderId = orderId;
        this.productId = productId;
        this.productSku = productSku;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.qty = qty;
        this.subtotal = subtotal;
        this.createdAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public List<OrderItems> readByOrderId(int orderId) {
        return Database.read(session -> session.createQuery("""
                from OrderItem item
                where item.order.id = :orderId
                order by item.id
                """, OrderItem.class)
                .setParameter("orderId", orderId)
                .getResultList()
                .stream()
                .map(OrderItems::fromEntity)
                .toList());
    }

    private static OrderItems fromEntity(OrderItem item) {
        return new OrderItems(item.getId(), item.getOrder().getId(), item.getProduct().getId(),
                item.getProductSku(), item.getProductName(), item.getUnitPrice(), item.getQty(),
                item.getSubtotal(), format(item.getCreatedAt()));
    }

    private static String format(Instant value) {
        return value == null ? null : value.toString();
    }
}
