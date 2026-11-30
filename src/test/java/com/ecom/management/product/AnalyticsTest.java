package com.ecom.management.product;

import static org.junit.jupiter.api.Assertions.*;

import com.ecom.management.product.database.Database;
import com.ecom.management.product.repositories.Analytics;
import com.ecom.management.product.repositories.Analytics.GroupRow;
import com.ecom.management.product.repositories.Analytics.ProductSummary;
import com.ecom.management.product.repositories.Brands;
import com.ecom.management.product.repositories.Categories;
import com.ecom.management.product.repositories.Products;

import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AnalyticsTest {

    private Analytics analytics;

    @BeforeEach
    void setUp() throws Exception {
        Database db = Database.get();
        try (Statement stmt = db.connection.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute("DROP TABLE IF EXISTS products;");
            stmt.execute("DROP TABLE IF EXISTS brands;");
            stmt.execute("DROP TABLE IF EXISTS categories;");
        }
        Categories categories = new Categories();
        Brands brands = new Brands();
        Products products = new Products();

        categories.name = "Mouse";
        categories.slug = "mouse";
        categories.create();
        categories.name = "Keyboard"; // kategori tanpa produk
        categories.slug = "keyboard";
        categories.create();
        int mouseId = categories.readAll().get(0).getId();

        brands.name = "Logitech";
        brands.slug = "logitech";
        brands.create();
        int brandId = brands.readAll().get(0).getId();

        add(products, mouseId, brandId, "A1", 100_000L, 10, true);
        add(products, mouseId, null, "A2", 200_000L, 0, true);
        add(products, mouseId, brandId, "A3", 300_000L, 3, false);

        analytics = new Analytics();
    }

    private static void add(Products p, int categoryId, Integer brandId, String sku, long price, int stock,
            boolean active) throws Exception {
        Products item = new Products();
        item.categoryId = categoryId;
        item.brandId = brandId;
        item.sku = sku;
        item.name = "Produk " + sku;
        item.slug = "produk-" + sku.toLowerCase();
        item.price = price;
        item.stock = stock;
        item.isActive = active;
        assertTrue(item.create());
    }

    @Test
    void productSummary() throws Exception {
        ProductSummary s = analytics.productSummary();
        assertEquals(3, s.total);
        assertEquals(2, s.active);
        assertEquals(1, s.inactive);
        assertEquals(1, s.outOfStock);
        assertEquals(1, s.lowStock);
        assertEquals(13, s.totalUnits);
        assertEquals(1_000_000L + 900_000L, s.inventoryValue);
        assertEquals(200_000L, s.avgPrice);
        assertEquals(100_000L, s.minPrice);
        assertEquals(300_000L, s.maxPrice);
    }

    @Test
    void lowStockOnlyListsActiveProducts() throws Exception {
        var rows = analytics.lowStockProducts(10);
        assertEquals(1, rows.size());
        assertEquals("A2", rows.get(0).sku);
    }

    @Test
    void categoryAndBrandAggregates() throws Exception {
        assertEquals(1, analytics.categorySummary().empty);
        List<GroupRow> byCategory = analytics.byCategory();
        assertEquals(2, byCategory.size());
        assertEquals("Mouse", byCategory.get(0).name);
        assertEquals(3, byCategory.get(0).products);
        assertEquals(0, byCategory.get(1).products);

        assertEquals(1, analytics.brandSummary().productsWithoutBrand);
        assertEquals(2, analytics.byBrand().get(0).products);
    }
}
