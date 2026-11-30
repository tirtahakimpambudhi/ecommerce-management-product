package com.ecom.management.product.views;

import static dev.tamboui.toolkit.Toolkit.fill;
import static dev.tamboui.toolkit.Toolkit.formField;
import static dev.tamboui.toolkit.Toolkit.length;

import java.util.List;

import com.ecom.management.product.controllers.ProductController;
import com.ecom.management.product.repositories.Products;

import dev.tamboui.layout.Constraint;
import dev.tamboui.style.Color;
import dev.tamboui.style.Style;
import dev.tamboui.toolkit.element.Element;
import dev.tamboui.toolkit.event.EventResult;
import dev.tamboui.tui.event.KeyEvent;
import dev.tamboui.widgets.form.FieldType;
import dev.tamboui.widgets.form.FormState;

class ProductView extends ResourceView<Products> {

    private final ProductController products;

    ProductView(ProductController controller) {
        super(controller);
        this.products = controller;
    }

    @Override
    protected String title() {
        return "Daftar Produk";
    }

    @Override
    protected String[] header() {
        return new String[] { "ID", "SKU", "Nama", "Kategori", "Brand", "Harga", "Stok", "Aktif" };
    }

    @Override
    protected Constraint[] widths() {
        return new Constraint[] { length(4), length(12), fill(3), fill(2), fill(2), length(15), length(6), length(5) };
    }

    @Override
    protected String[] cells(Products p) {
        return new String[] {
                Integer.toString(p.getId()),
                p.sku,
                p.name,
                products.categoryName(p.categoryId),
                products.brandName(p.brandId),
                Formats.rupiah(p.price),
                Integer.toString(p.stock),
                p.isActive ? "ya" : "tidak"
        };
    }

    @Override
    protected Style rowStyle(Products p) {
        if (!p.isActive) {
            return Style.EMPTY.fg(Color.DARK_GRAY);
        }
        return p.stock == 0 ? Style.EMPTY.fg(Color.YELLOW) : Style.EMPTY;
    }

    @Override
    protected String extraHelp() {
        return "  a aktif/nonaktif";
    }

    @Override
    protected EventResult handleExtraKey(KeyEvent event) {
        if (event.isChar('a')) {
            products.toggleActive();
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

    @Override
    protected List<Element> formFields(FormState form) {
        return List.of(
                formField("Kategori", form.selectField(ProductController.CATEGORY))
                        .id("form-category").labelWidth(LABEL_WIDTH),
                formField("Brand", form.selectField(ProductController.BRAND))
                        .id("form-brand").labelWidth(LABEL_WIDTH),
                textField("SKU", form, ProductController.SKU, "mis. SKU-M001", "form-sku"),
                textField("Nama", form, ProductController.NAME, "nama produk", "form-name"),
                textField("Slug", form, ProductController.SLUG, "kosong = otomatis dari nama", "form-slug"),
                textField("Deskripsi", form, ProductController.DESCRIPTION, "opsional", "form-description"),
                textField("Harga (Rp)", form, ProductController.PRICE, "mis. 150000", "form-price"),
                textField("Stok", form, ProductController.STOCK, "mis. 10", "form-stock"),
                formField("Aktif", form.booleanField(ProductController.ACTIVE), FieldType.CHECKBOX)
                        .id("form-active").labelWidth(LABEL_WIDTH)
                        .checkedColor(Color.GREEN));
    }

    private Element textField(String label, FormState form, String field, String placeholder, String id) {
        return formField(label, form.textField(field))
                .id(id).labelWidth(LABEL_WIDTH)
                .placeholder(placeholder)
                .arrowNavigation(true)
                .onSubmit(controller::submit);
    }

    @Override
    protected String formHint() {
        return "Tab pindah • ←→ ubah pilihan • Spasi centang • Enter simpan • Esc batal";
    }

    @Override
    protected int formWidth() {
        return 76;
    }
}
