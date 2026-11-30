package com.ecom.management.product.controllers;

import java.util.List;

import com.ecom.management.product.repositories.Brands;

import dev.tamboui.widgets.form.FormState;

public class BrandController extends CrudController<Brands> {

    public static final String NAME = "name";
    public static final String SLUG = "slug";

    private final Brands repository;

    public BrandController() throws Exception {
        this.repository = new Brands();
    }

    @Override
    public String entityName() {
        return "brand";
    }

    @Override
    protected List<Brands> fetchAll() throws Exception {
        return repository.readAll();
    }

    @Override
    protected int idOf(Brands item) {
        return item.getId();
    }

    @Override
    protected FormState buildForm(Brands existing) {
        return FormState.builder()
                .textField(NAME, existing == null ? "" : existing.name)
                .textField(SLUG, existing == null ? "" : existing.slug)
                .build();
    }

    @Override
    protected void persist(Brands existing, FormState form) throws Exception {
        String name = required(form, NAME, "Nama");
        String slug = form.textValue(SLUG).trim();
        slug = Slugs.of(slug.isEmpty() ? name : slug);
        if (slug.isEmpty()) {
            throw new FormException("Slug tidak valid, isi dengan huruf atau angka.");
        }

        Brands target = existing != null ? existing : new Brands();
        target.name = name;
        target.slug = slug;
        if (existing == null) {
            target.create();
        } else {
            target.update();
        }
    }

    @Override
    protected void remove(Brands item) throws Exception {
        item.delete();
    }

    @Override
    public String describe(Brands item) {
        return item.name + " (" + item.slug + ")";
    }
}
