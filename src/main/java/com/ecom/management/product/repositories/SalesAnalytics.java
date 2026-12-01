package com.ecom.management.product.repositories;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import com.ecom.management.product.database.Database;

/**
 * Query agregat penjualan melalui Hibernate.
 */
public class SalesAnalytics {
    public static class SalesSummary {
        public int totalOrders;
        public int todayOrders;
        public long totalRevenue;
        public long todayRevenue;
        public long avgOrderValue;
        public int totalItemsSold;
    }

    public static class TopProductRow {
        public int productId;
        public String productSku;
        public String productName;
        public int qtySold;
        public long revenue;
    }

    public static class PaymentMethodRow {
        public String method;
        public String methodLabel;
        public int orderCount;
        public long revenue;
    }

    public SalesAnalytics() {
        Database.getSessionFactory();
    }

    public SalesSummary summary() {
        var todayStart = LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
        var tomorrowStart = todayStart.plusSeconds(24 * 60 * 60);
        Object[] values = Database.read(session -> session.createQuery("""
                select count(o),
                       coalesce(sum(case when o.createdAt >= :todayStart and o.createdAt < :tomorrowStart
                                         then 1 else 0 end), 0),
                       coalesce(sum(o.totalAmount), 0),
                       coalesce(sum(case when o.createdAt >= :todayStart and o.createdAt < :tomorrowStart
                                         then o.totalAmount else 0 end), 0),
                       coalesce(avg(o.totalAmount), 0)
                from Order o
                where o.status = :completed
                """, Object[].class)
                .setParameter("todayStart", todayStart)
                .setParameter("tomorrowStart", tomorrowStart)
                .setParameter("completed", Orders.Status.COMPLETED.name())
                .getSingleResult());

        Long itemCount = Database.read(session -> session.createQuery("""
                select coalesce(sum(item.qty), 0)
                from OrderItem item
                where item.order.status = :completed
                """, Long.class)
                .setParameter("completed", Orders.Status.COMPLETED.name())
                .getSingleResult());

        SalesSummary summary = new SalesSummary();
        summary.totalOrders = number(values[0]).intValue();
        summary.todayOrders = number(values[1]).intValue();
        summary.totalRevenue = number(values[2]).longValue();
        summary.todayRevenue = number(values[3]).longValue();
        summary.avgOrderValue = number(values[4]).longValue();
        summary.totalItemsSold = itemCount.intValue();
        return summary;
    }

    public List<TopProductRow> topProducts(int limit) {
        List<Object[]> values = Database.read(session -> session.createQuery("""
                select item.product.id, item.productSku, item.productName,
                       sum(item.qty), sum(item.subtotal)
                from OrderItem item
                where item.order.status = :completed
                group by item.product.id, item.productSku, item.productName
                order by sum(item.qty) desc, item.product.id
                """, Object[].class)
                .setParameter("completed", Orders.Status.COMPLETED.name())
                .setMaxResults(limit)
                .getResultList());
        List<TopProductRow> rows = new ArrayList<>(values.size());
        for (Object[] value : values) {
            TopProductRow row = new TopProductRow();
            row.productId = number(value[0]).intValue();
            row.productSku = (String) value[1];
            row.productName = (String) value[2];
            row.qtySold = number(value[3]).intValue();
            row.revenue = number(value[4]).longValue();
            rows.add(row);
        }
        return rows;
    }

    public List<PaymentMethodRow> byPaymentMethod() {
        List<Object[]> values = Database.read(session -> session.createQuery("""
                select o.paymentMethod, count(o), coalesce(sum(o.totalAmount), 0)
                from Order o
                where o.status = :completed
                group by o.paymentMethod
                order by sum(o.totalAmount) desc
                """, Object[].class)
                .setParameter("completed", Orders.Status.COMPLETED.name())
                .getResultList());
        List<PaymentMethodRow> rows = new ArrayList<>(values.size());
        for (Object[] value : values) {
            PaymentMethodRow row = new PaymentMethodRow();
            row.method = (String) value[0];
            row.methodLabel = labelOf(row.method);
            row.orderCount = number(value[1]).intValue();
            row.revenue = number(value[2]).longValue();
            rows.add(row);
        }
        return rows;
    }

    private static String labelOf(String method) {
        return "QRIS".equals(method) ? "QRIS" : "Cash";
    }

    private static Number number(Object value) {
        return (Number) value;
    }
}
