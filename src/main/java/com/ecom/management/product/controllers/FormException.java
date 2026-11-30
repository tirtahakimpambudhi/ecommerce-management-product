package com.ecom.management.product.controllers;

/**
 * Kesalahan validasi input form. Pesannya aman ditampilkan langsung ke pengguna.
 */
public class FormException extends Exception {
    private static final long serialVersionUID = 1L;

    public FormException(String message) {
        super(message);
    }
}
