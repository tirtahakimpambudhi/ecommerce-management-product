package com.ecom.management.product.controllers;

import java.util.List;

import com.ecom.management.product.repositories.OrderItems;
import com.ecom.management.product.repositories.Orders;
import com.ecom.management.product.repositories.SalesAnalytics;
import com.ecom.management.product.repositories.SalesAnalytics.PaymentMethodRow;
import com.ecom.management.product.repositories.SalesAnalytics.SalesSummary;
import com.ecom.management.product.repositories.SalesAnalytics.TopProductRow;

/**
 * Controller analisis penjualan (Kasir).
 * Memuat statistik agregat dari database dan menyimpan hasilnya agar view bisa membacanya.
 */
public class SalesAnalysisController {

    private static final int TOP = 5;

    private final SalesAnalytics analytics;
    private final OrderItems orderItemsRepo;
    private final Orders ordersRepo;

    private String error;
    private SalesSummary summary;
    private List<TopProductRow> topProducts = List.of();
    private List<PaymentMethodRow> byMethod  = List.of();
    private List<Orders> recentOrders        = List.of();
    private List<OrderItems> detailItems     = List.of();
    private Orders selectedOrder;

    // daftar riwayat
    private int orderListIndex = 0;
    private boolean showingDetail = false;

    public SalesAnalysisController() throws Exception {
        this.analytics       = new SalesAnalytics();
        this.orderItemsRepo  = new OrderItems();
        this.ordersRepo      = new Orders();
    }

    // ---------------------------------------------------------------- load

    /** Muat ulang semua data analitik. */
    public void load() {
        error = null;
        try {
            summary    = analytics.summary();
            topProducts = analytics.topProducts(TOP);
            byMethod   = analytics.byPaymentMethod();
        } catch (Exception e) {
            error = "Gagal menghitung analisis: " + (e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    /** Muat ulang daftar riwayat transaksi. */
    public void loadOrders() {
        error = null;
        try {
            recentOrders = ordersRepo.readAll();
            showingDetail = false;
            orderListIndex = 0;
            selectedOrder  = null;
        } catch (Exception e) {
            error = "Gagal memuat riwayat: " + (e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    /** Buka detail order yang sedang dipilih. */
    public void openSelectedOrder() {
        if (recentOrders.isEmpty()) return;
        selectedOrder = recentOrders.get(orderListIndex);
        try {
            detailItems = orderItemsRepo.readByOrderId(selectedOrder.getId());
        } catch (Exception e) {
            detailItems = List.of();
            error = "Gagal memuat detail: " + e.getMessage();
        }
        showingDetail = true;
    }

    public void closeDetail() {
        showingDetail = false;
        selectedOrder = null;
        detailItems   = List.of();
    }

    // ---------------------------------------------------------------- navigasi daftar

    public void listMoveUp() {
        if (!recentOrders.isEmpty()) {
            orderListIndex = Math.max(0, orderListIndex - 1);
        }
    }

    public void listMoveDown() {
        if (!recentOrders.isEmpty()) {
            orderListIndex = Math.min(recentOrders.size() - 1, orderListIndex + 1);
        }
    }

    // ---------------------------------------------------------------- getter

    public String error()                       { return error; }
    public void clearError()                    { error = null; }
    public SalesSummary summary()               { return summary; }
    public List<TopProductRow> topProducts()    { return topProducts; }
    public List<PaymentMethodRow> byMethod()    { return byMethod; }
    public List<Orders> recentOrders()          { return recentOrders; }
    public int orderListIndex()                 { return orderListIndex; }
    public boolean isShowingDetail()            { return showingDetail; }
    public Orders selectedOrder()               { return selectedOrder; }
    public List<OrderItems> detailItems()       { return detailItems; }
}
