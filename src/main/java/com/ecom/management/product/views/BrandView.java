package com.ecom.management.product.views;

import static dev.tamboui.toolkit.Toolkit.fill;
import static dev.tamboui.toolkit.Toolkit.formField;
import static dev.tamboui.toolkit.Toolkit.length;

import java.util.List;

import com.ecom.management.product.controllers.BrandController;
import com.ecom.management.product.repositories.Brands;

import dev.tamboui.layout.Constraint;
import dev.tamboui.toolkit.element.Element;
import dev.tamboui.widgets.form.FormState;

class BrandView extends ResourceView<Brands> {

    BrandView(BrandController controller) {
        super(controller);
    }

    @Override
    protected String title() {
        return "Daftar Brand";
    }

    @Override
    protected String[] header() {
        return new String[] { "ID", "Nama", "Slug", "Diperbarui" };
    }

    @Override
    protected Constraint[] widths() {
        return new Constraint[] { length(5), fill(2), fill(2), length(16) };
    }

    @Override
    protected String[] cells(Brands c) {
        return new String[] {
                Integer.toString(c.getId()),
                c.name,
                c.slug,
                Formats.timestamp(c.updatedAt)
        };
    }

    @Override
    protected List<Element> formFields(FormState form) {
        return List.of(
                formField("Nama", form.textField(BrandController.NAME))
                        .id("form-name").labelWidth(LABEL_WIDTH)
                        .placeholder("mis. Logitech")
                        .arrowNavigation(true)
                        .onSubmit(controller::submit),
                formField("Slug", form.textField(BrandController.SLUG))
                        .id("form-slug").labelWidth(LABEL_WIDTH)
                        .placeholder("kosong = otomatis dari nama")
                        .arrowNavigation(true)
                        .onSubmit(controller::submit));
    }

    @Override
    protected int formWidth() {
        return 56;
    }
}
