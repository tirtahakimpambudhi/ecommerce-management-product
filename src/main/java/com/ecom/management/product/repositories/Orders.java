package com.ecom.management.product.repositories;

import java.time.LocalDate;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.ecom.management.product.database.Database;
import com.ecom.management.product.models.Order;
import com.ecom.management.product.models.OrderItem;
import com.ecom.management.product.models.Product;

/**
 * Repository order dan checkout yang mengurangi stok dalam transaksi Hibernate yang sama.
 */
public class Orders {
    public enum PaymentMethod {
        CASH, QRIS;

        public String label() {
            return this == QRIS ? "QRIS" : "Cash";
        }
    }

    public enum Status {
        COMPLETED, VOIDED
    }

    private int id;
    public String invoiceNo = "";
    public Status status = Status.COMPLETED;
    public PaymentMethod paymentMethod = PaymentMethod.CASH;
    public long totalAmount;
    public long paidAmount;
    public long changeAmount;
    public String note;
    public String createdAt;
    public String updatedAt;

    public Orders() {
    }

    public Orders(int id, String invoiceNo, Status status, PaymentMethod paymentMethod,
            long totalAmount, long paidAmount, long changeAmount, String note,
            String createdAt, String updatedAt) {
        this.id = id;
        this.invoiceNo = invoiceNo;
        this.status = status;
        this.paymentMethod = paymentMethod;
        this.totalAmount = totalAmount;
        this.paidAmount = paidAmount;
        this.changeAmount = changeAmount;
        this.note = note;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public int getId() {
        return id;
    }

    public List<Orders> readAll() {
        return Database.read(session -> session
                .createQuery("from Order o order by o.id desc", Order.class)
                .getResultList()
                .stream()
                .map(Orders::fromEntity)
                .toList());
    }

    public Orders readById(int id) {
        return Database.read(session -> {
            Order order = session.find(Order.class, id);
            return order == null ? null : fromEntity(order);
        });
    }

    public int createWithItems(List<OrderItems> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Keranjang tidak boleh kosong.");
        }
        if (invoiceNo == null || invoiceNo.isBlank()) {
            throw new IllegalArgumentException("Nomor invoice wajib diisi.");
        }
        if (status == null || paymentMethod == null) {
            throw new IllegalArgumentException("Status dan metode pembayaran wajib diisi.");
        }

        Order saved = Database.inTransaction(session -> {
            Map<Integer, Product> products = new LinkedHashMap<>();
            Map<Integer, Integer> requestedQuantities = new LinkedHashMap<>();
            for (OrderItems item : items) {
                if (item.qty <= 0) {
                    throw new IllegalArgumentException("Jumlah item harus lebih dari 0.");
                }
                Product product = products.get(item.productId);
                if (product == null) {
                    product = session.find(Product.class, item.productId);
                    if (product == null || !product.isActive()) {
                        throw new IllegalStateException(
                                "Produk '" + item.productName + "' tidak aktif atau tidak ditemukan.");
                    }
                    products.put(item.productId, product);
                }
                requestedQuantities.merge(item.productId, item.qty, Math::addExact);
            }

            for (Map.Entry<Integer, Integer> entry : requestedQuantities.entrySet()) {
                Product product = products.get(entry.getKey());
                if (product.getStock() < entry.getValue()) {
                    throw new IllegalStateException(
                            "Stok '" + product.getName() + "' tidak mencukupi. Tersedia: "
                                    + product.getStock() + ", diminta: " + entry.getValue() + ".");
                }
            }

            Order order = new Order();
            order.setInvoiceNo(invoiceNo);
            order.setStatus(status.name());
            order.setPaymentMethod(paymentMethod.name());
            order.setTotalAmount(totalAmount);
            order.setPaidAmount(paidAmount);
            order.setChangeAmount(changeAmount);
            order.setNote(note);

            for (OrderItems item : items) {
                OrderItem entity = new OrderItem();
                entity.setOrder(order);
                entity.setProduct(products.get(item.productId));
                entity.setProductSku(item.productSku);
                entity.setProductName(item.productName);
                entity.setUnitPrice(item.unitPrice);
                entity.setQty(item.qty);
                entity.setSubtotal(item.subtotal);
                order.getItems().add(entity);
            }

            for (Map.Entry<Integer, Integer> entry : requestedQuantities.entrySet()) {
                Product product = products.get(entry.getKey());
                product.setStock(product.getStock() - entry.getValue());
            }
            session.persist(order);
            return order;
        });

        copyFrom(saved);
        return id;
    }

    public static String generateInvoiceNo() {
        String today = LocalDate.now(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String prefix = "TRX-" + today + "-";
        long count = Database.read(session -> session
                .createQuery("select count(o) from Order o where o.invoiceNo like :prefix", Long.class)
                .setParameter("prefix", prefix + "%")
                .getSingleResult());
        return String.format("%s%04d", prefix, count + 1);
    }

    private static Orders fromEntity(Order order) {
        return new Orders(order.getId(), order.getInvoiceNo(), Status.valueOf(order.getStatus()),
                PaymentMethod.valueOf(order.getPaymentMethod()), order.getTotalAmount(), order.getPaidAmount(),
                order.getChangeAmount(), order.getNote(), format(order.getCreatedAt()), format(order.getUpdatedAt()));
    }

    private void copyFrom(Order order) {
        id = order.getId();
        createdAt = format(order.getCreatedAt());
        updatedAt = format(order.getUpdatedAt());
    }

    private static String format(Instant value) {
        return value == null ? null : value.toString();
    }
}
