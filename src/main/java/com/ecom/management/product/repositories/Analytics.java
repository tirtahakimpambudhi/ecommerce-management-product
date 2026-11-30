package com.ecom.management.product.repositories;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.ecom.management.product.database.Database;

/**
 * Query agregat read-only untuk layar analisis. Semua angka dihitung di SQLite agar tetap ringan
 * walaupun datanya besar.
 */
public class Analytics {

    /** Batas stok yang dianggap "menipis". */
    public static final int LOW_STOCK = 5;

    private final Database database;

    public Analytics() throws SQLException {
        this.database = Database.get();
    }

    // ------------------------------------------------------------------ model

    /** Ringkasan seluruh produk. */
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

    /** Satu baris agregat per kategori atau per brand. */
    public static class GroupRow {
        public int id;
        public String name;
        public int products;
        public int activeProducts;
        public long units;
        public long inventoryValue;
        public long avgPrice;
    }

    /** Produk ringkas untuk daftar peringkat. */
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

    // ------------------------------------------------------------------ produk

    public ProductSummary productSummary() throws SQLException {
        String sql = """
                SELECT COUNT(*),
                       COALESCE(SUM(CASE WHEN is_active = 1 THEN 1 ELSE 0 END), 0),
                       COALESCE(SUM(CASE WHEN stock = 0 THEN 1 ELSE 0 END), 0),
                       COALESCE(SUM(CASE WHEN stock > 0 AND stock <= ? THEN 1 ELSE 0 END), 0),
                       COALESCE(SUM(stock), 0),
                       COALESCE(SUM(price * stock), 0),
                       COALESCE(CAST(AVG(price) AS INTEGER), 0),
                       COALESCE(MIN(price), 0),
                       COALESCE(MAX(price), 0)
                FROM products
                """;
        try (PreparedStatement ps = database.connection.prepareStatement(sql)) {
            ps.setInt(1, LOW_STOCK);
            try (ResultSet rs = ps.executeQuery()) {
                ProductSummary s = new ProductSummary();
                if (rs.next()) {
                    s.total = rs.getInt(1);
                    s.active = rs.getInt(2);
                    s.inactive = s.total - s.active;
                    s.outOfStock = rs.getInt(3);
                    s.lowStock = rs.getInt(4);
                    s.totalUnits = rs.getLong(5);
                    s.inventoryValue = rs.getLong(6);
                    s.avgPrice = rs.getLong(7);
                    s.minPrice = rs.getLong(8);
                    s.maxPrice = rs.getLong(9);
                }
                return s;
            }
        }
    }

    /** Produk dengan nilai inventori (harga x stok) terbesar. */
    public List<ProductRow> topProductsByInventoryValue(int limit) throws SQLException {
        return productRows("ORDER BY price * stock DESC, id ASC LIMIT ?", limit, null);
    }

    /** Produk aktif yang stoknya habis atau menipis, stok paling sedikit lebih dulu. */
    public List<ProductRow> lowStockProducts(int limit) throws SQLException {
        return productRows("WHERE is_active = 1 AND stock <= ? ORDER BY stock ASC, id ASC LIMIT ?", limit,
                LOW_STOCK);
    }

    private List<ProductRow> productRows(String tail, int limit, Integer threshold) throws SQLException {
        String sql = "SELECT id, sku, name, stock, price, price * stock FROM products " + tail;
        List<ProductRow> rows = new ArrayList<>();
        try (PreparedStatement ps = database.connection.prepareStatement(sql)) {
            int index = 1;
            if (threshold != null) {
                ps.setInt(index++, threshold);
            }
            ps.setInt(index, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ProductRow r = new ProductRow();
                    r.id = rs.getInt(1);
                    r.sku = rs.getString(2);
                    r.name = rs.getString(3);
                    r.stock = rs.getInt(4);
                    r.price = rs.getLong(5);
                    r.inventoryValue = rs.getLong(6);
                    rows.add(r);
                }
            }
        }
        return rows;
    }

    // ------------------------------------------------------------------ kategori

    public CategorySummary categorySummary() throws SQLException {
        CategorySummary s = new CategorySummary();
        String sql = """
                SELECT COUNT(*),
                       COALESCE(SUM(CASE WHEN (SELECT COUNT(*) FROM products p WHERE p.category_id = c.id) = 0
                                         THEN 1 ELSE 0 END), 0)
                FROM categories c
                """;
        try (PreparedStatement ps = database.connection.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                s.total = rs.getInt(1);
                s.empty = rs.getInt(2);
                s.withProducts = s.total - s.empty;
            }
        }
        try (PreparedStatement ps = database.connection.prepareStatement("SELECT COUNT(*) FROM products");
                ResultSet rs = ps.executeQuery()) {
            int products = rs.next() ? rs.getInt(1) : 0;
            s.avgProductsPerCategory = s.total == 0 ? 0 : (double) products / s.total;
        }
        return s;
    }

    /** Agregat per kategori, termasuk kategori tanpa produk. Diurutkan dari nilai inventori terbesar. */
    public List<GroupRow> byCategory() throws SQLException {
        return groupRows("categories", "category_id");
    }

    // ------------------------------------------------------------------ brand

    public BrandSummary brandSummary() throws SQLException {
        BrandSummary s = new BrandSummary();
        String sql = """
                SELECT COUNT(*),
                       COALESCE(SUM(CASE WHEN (SELECT COUNT(*) FROM products p WHERE p.brand_id = b.id) = 0
                                         THEN 1 ELSE 0 END), 0)
                FROM brands b
                """;
        try (PreparedStatement ps = database.connection.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                s.total = rs.getInt(1);
                s.empty = rs.getInt(2);
                s.withProducts = s.total - s.empty;
            }
        }
        try (PreparedStatement ps = database.connection.prepareStatement(
                "SELECT COUNT(*), COALESCE(SUM(CASE WHEN brand_id IS NULL THEN 1 ELSE 0 END), 0) FROM products");
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                int products = rs.getInt(1);
                s.productsWithoutBrand = rs.getInt(2);
                s.avgProductsPerBrand = s.total == 0 ? 0 : (double) (products - s.productsWithoutBrand) / s.total;
            }
        }
        return s;
    }

    /** Agregat per brand, termasuk brand tanpa produk. Diurutkan dari nilai inventori terbesar. */
    public List<GroupRow> byBrand() throws SQLException {
        return groupRows("brands", "brand_id");
    }

    // ------------------------------------------------------------------ bersama

    /** {@code table} dan {@code fk} berasal dari konstanta di atas, bukan input pengguna. */
    private List<GroupRow> groupRows(String table, String fk) throws SQLException {
        String sql = "SELECT g.id, g.name, COUNT(p.id), "
                + "COALESCE(SUM(CASE WHEN p.is_active = 1 THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(p.stock), 0), "
                + "COALESCE(SUM(p.price * p.stock), 0), "
                + "COALESCE(CAST(AVG(p.price) AS INTEGER), 0) "
                + "FROM " + table + " g LEFT JOIN products p ON p." + fk + " = g.id "
                + "GROUP BY g.id, g.name "
                + "ORDER BY 6 DESC, g.id ASC";
        List<GroupRow> rows = new ArrayList<>();
        try (PreparedStatement ps = database.connection.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                GroupRow r = new GroupRow();
                r.id = rs.getInt(1);
                r.name = rs.getString(2);
                r.products = rs.getInt(3);
                r.activeProducts = rs.getInt(4);
                r.units = rs.getLong(5);
                r.inventoryValue = rs.getLong(6);
                r.avgPrice = rs.getLong(7);
                rows.add(r);
            }
        }
        return rows;
    }
}
