package com.ecom.management.product.controllers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.ecom.management.product.repositories.Brands;
import com.ecom.management.product.repositories.Categories;
import com.ecom.management.product.repositories.Products;

import dev.tamboui.widgets.form.FormState;

public class ProductController extends CrudController<Products> {

    public static final String CATEGORY = "category";
    public static final String BRAND = "brand";
    public static final String SKU = "sku";
    public static final String NAME = "name";
    public static final String SLUG = "slug";
    public static final String DESCRIPTION = "description";
    public static final String PRICE = "price";
    public static final String STOCK = "stock";
    public static final String ACTIVE = "active";

    public static final String NO_BRAND = "(Tanpa brand)";

    private final Products repository;
    private final Categories categoryRepository;
    private final Brands brandRepository;

    private final Map<Integer, String> categoryNames = new HashMap<>();
    private final Map<Integer, String> brandNames = new HashMap<>();

    // Pilihan yang sedang tampil di form (indeks select -> entitas).
    private List<Categories> formCategories = List.of();
    private List<Brands> formBrands = List.of();

    public ProductController() throws Exception {
        this.categoryRepository = new Categories();
        this.brandRepository = new Brands();
        this.repository = new Products();
    }

    @Override
    public String entityName() {
        return "produk";
    }

    /** Memuat ulang produk sekaligus nama kategori/brand yang mungkin berubah di layar lain. */
    @Override
    public void reload() {
        try {
            categoryNames.clear();
            for (Categories c : categoryRepository.readAll()) {
                categoryNames.put(c.getId(), c.name);
            }
            brandNames.clear();
            for (Brands b : brandRepository.readAll()) {
                brandNames.put(b.getId(), b.name);
            }
        } catch (Exception e) {
            fail("Gagal memuat kategori/brand: " + friendly(e));
        }
        super.reload();
    }

    public String categoryName(int categoryId) {
        return categoryNames.getOrDefault(categoryId, "#" + categoryId);
    }

    public String brandName(Integer brandId) {
        if (brandId == null) {
            return "-";
        }
        return brandNames.getOrDefault(brandId, "#" + brandId);
    }

    @Override
    protected List<Products> fetchAll() throws Exception {
        return repository.readAll();
    }

    @Override
    protected int idOf(Products item) {
        return item.getId();
    }

    @Override
    protected FormState buildForm(Products existing) throws Exception {
        formCategories = categoryRepository.readAll();
        if (formCategories.isEmpty()) {
            throw new FormException("Belum ada kategori. Buat kategori terlebih dahulu di tab Kategori (F2).");
        }
        formBrands = brandRepository.readAll();

        List<String> categoryOptions = new ArrayList<>();
        int categoryIndex = 0;
        for (int i = 0; i < formCategories.size(); i++) {
            Categories c = formCategories.get(i);
            categoryOptions.add(c.name);
            if (existing != null && c.getId() == existing.categoryId) {
                categoryIndex = i;
            }
        }

        List<String> brandOptions = new ArrayList<>();
        brandOptions.add(NO_BRAND);
        int brandIndex = 0;
        for (int i = 0; i < formBrands.size(); i++) {
            Brands b = formBrands.get(i);
            brandOptions.add(b.name);
            if (existing != null && existing.brandId != null && b.getId() == existing.brandId) {
                brandIndex = i + 1;
            }
        }

        return FormState.builder()
                .selectField(CATEGORY, categoryOptions, categoryIndex)
                .selectField(BRAND, brandOptions, brandIndex)
                .textField(SKU, existing == null ? "" : existing.sku)
                .textField(NAME, existing == null ? "" : existing.name)
                .textField(SLUG, existing == null ? "" : existing.slug)
                .textField(DESCRIPTION, existing == null || existing.description == null ? "" : existing.description)
                .textField(PRICE, existing == null ? "" : Long.toString(existing.price))
                .textField(STOCK, existing == null ? "0" : Integer.toString(existing.stock))
                .booleanField(ACTIVE, existing == null || existing.isActive)
                .build();
    }

    @Override
    protected void persist(Products existing, FormState form) throws Exception {
        String sku = required(form, SKU, "SKU");
        String name = required(form, NAME, "Nama");
        String slug = Slugs.of(form.textValue(SLUG).trim().isEmpty() ? name : form.textValue(SLUG));
        if (slug.isEmpty()) {
            throw new FormException("Slug tidak valid, isi dengan huruf atau angka.");
        }
        long price = parseWhole(form.textValue(PRICE), "Harga");
        long stockValue = parseWhole(form.textValue(STOCK), "Stok");
        if (stockValue > Integer.MAX_VALUE) {
            throw new FormException("Stok terlalu besar.");
        }

        Categories category = formCategories.get(form.selectIndex(CATEGORY));
        int brandOption = form.selectIndex(BRAND);
        Integer brandId = brandOption <= 0 ? null : formBrands.get(brandOption - 1).getId();
        String description = form.textValue(DESCRIPTION).trim();

        Products target = existing != null ? existing : new Products();
        target.categoryId = category.getId();
        target.brandId = brandId;
        target.sku = sku;
        target.name = name;
        target.slug = slug;
        target.description = description.isEmpty() ? null : description;
        target.price = price;
        target.stock = (int) stockValue;
        target.isActive = form.booleanValue(ACTIVE);
        if (existing == null) {
            target.create();
        } else {
            target.update();
        }
    }

    @Override
    protected void remove(Products item) throws Exception {
        item.delete();
    }

    @Override
    public String describe(Products item) {
        return item.name + " (" + item.sku + ")";
    }

    /** Pintasan: aktif/nonaktifkan produk terpilih tanpa membuka form. */
    public void toggleActive() {
        Products item = selected();
        if (item == null) {
            warn("Pilih produk terlebih dahulu.");
            return;
        }
        item.isActive = !item.isActive;
        try {
            item.update();
        } catch (Exception e) {
            item.isActive = !item.isActive;
            fail("Gagal mengubah status: " + friendly(e));
            return;
        }
        ok("Produk '" + item.name + "' sekarang " + (item.isActive ? "aktif." : "nonaktif."));
    }

    /** Menerima angka bulat >= 0; pemisah ribuan titik/koma/spasi diabaikan (mis. "1.500.000"). */
    static long parseWhole(String raw, String label) throws FormException {
        String cleaned = raw == null ? "" : raw.replaceAll("[\\s.,]", "");
        if (cleaned.isEmpty()) {
            throw new FormException(label + " wajib diisi.");
        }
        if (!cleaned.matches("\\d{1,15}")) {
            throw new FormException(label + " harus berupa angka bulat tidak negatif.");
        }
        return Long.parseLong(cleaned);
    }
}
