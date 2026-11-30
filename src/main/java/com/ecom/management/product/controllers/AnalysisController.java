package com.ecom.management.product.controllers;

import java.util.List;

import com.ecom.management.product.controllers.AppController.Screen;
import com.ecom.management.product.repositories.Analytics;
import com.ecom.management.product.repositories.Analytics.BrandSummary;
import com.ecom.management.product.repositories.Analytics.CategorySummary;
import com.ecom.management.product.repositories.Analytics.GroupRow;
import com.ecom.management.product.repositories.Analytics.ProductRow;
import com.ecom.management.product.repositories.Analytics.ProductSummary;

/**
 * Memuat dan menyimpan hasil analisis untuk satu fitur (produk, kategori, atau brand) yang sedang
 * dibuka. View hanya membaca field hasilnya.
 */
public class AnalysisController {

    private static final int TOP = 5;

    private final Analytics analytics;

    private Screen loaded;
    private String error;

    private ProductSummary productSummary;
    private List<ProductRow> topProducts = List.of();
    private List<ProductRow> lowStock = List.of();
    private List<GroupRow> productsByCategory = List.of();
    private List<GroupRow> productsByBrand = List.of();

    private CategorySummary categorySummary;
    private List<GroupRow> categoryRows = List.of();

    private BrandSummary brandSummary;
    private List<GroupRow> brandRows = List.of();

    public AnalysisController() throws Exception {
        this.analytics = new Analytics();
    }

    /** Menghitung ulang analisis untuk fitur {@code screen}. Kesalahan disimpan di {@link #error()}. */
    public void load(Screen screen) {
        loaded = screen;
        error = null;
        try {
            switch (screen) {
                case PRODUCTS:
                    productSummary = analytics.productSummary();
                    topProducts = analytics.topProductsByInventoryValue(TOP);
                    lowStock = analytics.lowStockProducts(TOP);
                    productsByCategory = analytics.byCategory();
                    productsByBrand = analytics.byBrand();
                    break;
                case CATEGORIES:
                    categorySummary = analytics.categorySummary();
                    categoryRows = analytics.byCategory();
                    break;
                case BRANDS:
                    brandSummary = analytics.brandSummary();
                    brandRows = analytics.byBrand();
                    break;
                default:
                    break;
            }
        } catch (Exception e) {
            error = "Gagal menghitung analisis: " + (e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    public Screen loaded() {
        return loaded;
    }

    public String error() {
        return error;
    }

    public ProductSummary productSummary() {
        return productSummary;
    }

    public List<ProductRow> topProducts() {
        return topProducts;
    }

    public List<ProductRow> lowStock() {
        return lowStock;
    }

    public List<GroupRow> productsByCategory() {
        return productsByCategory;
    }

    public List<GroupRow> productsByBrand() {
        return productsByBrand;
    }

    public CategorySummary categorySummary() {
        return categorySummary;
    }

    public List<GroupRow> categoryRows() {
        return categoryRows;
    }

    public BrandSummary brandSummary() {
        return brandSummary;
    }

    public List<GroupRow> brandRows() {
        return brandRows;
    }
}
