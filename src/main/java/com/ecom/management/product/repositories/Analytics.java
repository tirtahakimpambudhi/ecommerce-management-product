package com.ecom.management.product.repositories;

import java.util.ArrayList;
import java.util.List;

import com.ecom.management.product.database.Database;
import com.ecom.management.product.models.Brand;
import com.ecom.management.product.models.Category;
import com.ecom.management.product.models.Product;

public class Analytics {
    public static final int LOW_STOCK = 5;

    public Analytics() {
        Database.getSessionFactory();
    }

    public static class ProductSummary {
        public int total;
        public int active;
        public int inactive;
        public int outOfStock;
        public int lowStock;
        public long totalUnits;
        public long inventoryValue;
        public long avgPrice;
        public long minPrice;
        public long maxPrice;
    }

    public static class GroupRow {
        public int id;
        public String name;
        public int products;
        public int activeProducts;
        public long units;
        public long inventoryValue;
        public long avgPrice;
    }

    public static class ProductRow {
        public int id;
        public String sku;
        public String name;
        public int stock;
        public long price;
        public long inventoryValue;
    }

    public static class CategorySummary {
        public int total;
        public int empty;
        public int withProducts;
        public double avgProductsPerCategory;
    }

    public static class BrandSummary {
        public int total;
        public int empty;
        public int withProducts;
        public int productsWithoutBrand;
        public double avgProductsPerBrand;
    }

    public ProductSummary productSummary() {
        Object[] values = Database.read(session -> session.createQuery("""
                select count(p),
                       coalesce(sum(case when p.isActive = true then 1 else 0 end), 0),
                       coalesce(sum(case when p.stock = 0 then 1 else 0 end), 0),
                       coalesce(sum(case when p.stock > 0 and p.stock <= :threshold then 1 else 0 end), 0),
                       coalesce(sum(p.stock), 0),
                       coalesce(sum(p.price * p.stock), 0),
                       coalesce(avg(p.price), 0),
                       coalesce(min(p.price), 0),
                       coalesce(max(p.price), 0)
                from Product p
                """, Object[].class)
                .setParameter("threshold", LOW_STOCK)
                .getSingleResult());

        ProductSummary summary = new ProductSummary();
        summary.total = number(values[0]).intValue();
        summary.active = number(values[1]).intValue();
        summary.inactive = summary.total - summary.active;
        summary.outOfStock = number(values[2]).intValue();
        summary.lowStock = number(values[3]).intValue();
        summary.totalUnits = number(values[4]).longValue();
        summary.inventoryValue = number(values[5]).longValue();
        summary.avgPrice = number(values[6]).longValue();
        summary.minPrice = number(values[7]).longValue();
        summary.maxPrice = number(values[8]).longValue();
        return summary;
    }

    public List<ProductRow> topProductsByInventoryValue(int limit) {
        return Database.read(session -> session.createQuery("""
                from Product p
                order by p.price * p.stock desc, p.id
                """, Product.class)
                .setMaxResults(limit)
                .getResultList()
                .stream()
                .map(Analytics::productRow)
                .toList());
    }

    public List<ProductRow> lowStockProducts(int limit) {
        return Database.read(session -> session.createQuery("""
                from Product p
                where p.isActive = true and p.stock <= :threshold
                order by p.stock, p.id
                """, Product.class)
                .setParameter("threshold", LOW_STOCK)
                .setMaxResults(limit)
                .getResultList()
                .stream()
                .map(Analytics::productRow)
                .toList());
    }

    public CategorySummary categorySummary() {
        List<GroupRow> rows = byCategory();
        CategorySummary summary = new CategorySummary();
        summary.total = rows.size();
        int products = 0;
        for (GroupRow row : rows) {
            products += row.products;
            if (row.products == 0) {
                summary.empty++;
            }
        }
        summary.withProducts = summary.total - summary.empty;
        summary.avgProductsPerCategory = summary.total == 0 ? 0 : (double) products / summary.total;
        return summary;
    }

    public List<GroupRow> byCategory() {
        return groupRows("""
                select c.id, c.name, count(p),
                       sum(case when p.isActive = true then 1 else 0 end),
                       coalesce(sum(p.stock), 0),
                       coalesce(sum(p.price * p.stock), 0),
                       coalesce(avg(p.price), 0)
                from Category c
                left join c.products p
                group by c.id, c.name
                order by 6 desc, c.id
                """);
    }

    public BrandSummary brandSummary() {
        List<GroupRow> rows = byBrand();
        long productsWithoutBrand = Database.read(session -> session
                .createQuery("select count(p) from Product p where p.brand is null", Long.class)
                .getSingleResult());
        BrandSummary summary = new BrandSummary();
        summary.total = rows.size();
        for (GroupRow row : rows) {
            if (row.products == 0) {
                summary.empty++;
            }
        }
        summary.withProducts = summary.total - summary.empty;
        summary.productsWithoutBrand = Math.toIntExact(productsWithoutBrand);
        summary.avgProductsPerBrand = summary.total == 0 ? 0
                : (double) (rows.stream().mapToInt(row -> row.products).sum()) / summary.total;
        return summary;
    }

    public List<GroupRow> byBrand() {
        return groupRows("""
                select b.id, b.name, count(p),
                       sum(case when p.isActive = true then 1 else 0 end),
                       coalesce(sum(p.stock), 0),
                       coalesce(sum(p.price * p.stock), 0),
                       coalesce(avg(p.price), 0)
                from Brand b
                left join b.products p
                group by b.id, b.name
                order by 6 desc, b.id
                """);
    }

    private List<GroupRow> groupRows(String hql) {
        List<Object[]> rows = Database.read(session -> session.createQuery(hql, Object[].class).getResultList());
        List<GroupRow> result = new ArrayList<>(rows.size());
        for (Object[] values : rows) {
            GroupRow row = new GroupRow();
            row.id = number(values[0]).intValue();
            row.name = (String) values[1];
            row.products = number(values[2]).intValue();
            row.activeProducts = number(values[3]).intValue();
            row.units = number(values[4]).longValue();
            row.inventoryValue = number(values[5]).longValue();
            row.avgPrice = number(values[6]).longValue();
            result.add(row);
        }
        return result;
    }

    private static ProductRow productRow(Product product) {
        ProductRow row = new ProductRow();
        row.id = product.getId();
        row.sku = product.getSku();
        row.name = product.getName();
        row.stock = product.getStock();
        row.price = product.getPrice();
        row.inventoryValue = row.price * row.stock;
        return row;
    }

    private static Number number(Object value) {
        return (Number) value;
    }
}
