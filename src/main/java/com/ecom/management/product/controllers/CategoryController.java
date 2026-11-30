package com.ecom.management.product.controllers;

import java.util.List;

import com.ecom.management.product.repositories.Categories;

import dev.tamboui.widgets.form.FormState;

public class CategoryController extends CrudController<Categories> {

    public static final String NAME = "name";
    public static final String SLUG = "slug";

    private final Categories repository;

    public CategoryController() throws Exception {
        this.repository = new Categories();
    }

    @Override
    public String entityName() {
        return "kategori";
    }

    @Override
    protected List<Categories> fetchAll() throws Exception {
        return repository.readAll();
    }

    @Override
    protected int idOf(Categories item) {
        return item.getId();
    }

    @Override
    protected FormState buildForm(Categories existing) {
        return FormState.builder()
                .textField(NAME, existing == null ? "" : existing.name)
                .textField(SLUG, existing == null ? "" : existing.slug)
                .build();
    }

    @Override
    protected void persist(Categories existing, FormState form) throws Exception {
        String name = required(form, NAME, "Nama");
        String slug = form.textValue(SLUG).trim();
        if (slug.isEmpty()) {
            slug = Slugs.of(name);
        } else {
            slug = Slugs.of(slug);
        }
        if (slug.isEmpty()) {
            throw new FormException("Slug tidak valid, isi dengan huruf atau angka.");
        }

        Categories target = existing != null ? existing : new Categories();
        target.name = name;
        target.slug = slug;
        if (existing == null) {
            target.create();
        } else {
            target.update();
        }
    }

    @Override
    protected void remove(Categories item) throws Exception {
        item.delete();
    }

    @Override
    public String describe(Categories item) {
        return item.name + " (" + item.slug + ")";
    }
}
