package com.ecom.management.product;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Scanner;

/** Mode CLI untuk membandingkan penawaran supplier dalam satu sesi. */
public final class SupplierComparison {

    private SupplierComparison() {
    }

    private static final class Offer {
        private final String supplier;
        private final long hargasatuan;
        private final long ongkir;
        private final long biayaadmin;

        private Offer(String supplier, long hargasatuan, long ongkir, long biayaadmin) {
            this.supplier = supplier;
            this.hargasatuan = hargasatuan;
            this.ongkir = ongkir;
            this.biayaadmin = biayaadmin;
        }

        private long total(int quantity) {
            return Math.addExact(Math.multiplyExact(hargasatuan, quantity), Math.addExact(ongkir, biayaadmin));
        }
    }

    /** Menjalankan menu perbandingan supplier sampai pengguna memilih keluar. */
    public static void run() {
        Scanner scanner = new Scanner(System.in);
        System.out.println("=== Perbandingan Penawaran Supplier ===");
        String itemName = readRequiredText(scanner, "Nama barang yang akan dibeli: ");
        int quantity = readInt(scanner, "Jumlah unit yang akan dibeli: ", 1, Integer.MAX_VALUE);
        Offer[] offers = new Offer[5];
        int offerCount = 0;
        int choice;

        do {
            System.out.println("\n1. Tambah penawaran supplier");
            System.out.println("2. Lihat perbandingan");
            System.out.println("0. Kembali ke menu utama");
            choice = readInt(scanner, "Pilih menu: ", 0, 2);
            if (choice == 1) {
                if (offerCount == offers.length) {
                    offers = growOffers(offers);
                }
                offers[offerCount++] = readOffer(scanner);
                System.out.println("Penawaran berhasil ditambahkan.");
            } else if (choice == 2) {
                compareOffers(itemName, offers, offerCount, quantity);
            }
        } while (choice != 0);
        System.out.println("Kembali ke menu utama.");
    }

    private static String readRequiredText(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.nextLine().trim();
            if (!value.isEmpty()) {
                return value;
            }
            System.out.println("Nama barang wajib diisi.");
        }
    }

    /** Membaca dan memvalidasi satu penawaran dari input pengguna. */
    private static Offer readOffer(Scanner scanner) {
        String name;
        do {
            System.out.print("Nama supplier: ");
            name = scanner.nextLine().trim();
            if (name.isEmpty()) {
                System.out.println("Nama supplier wajib diisi.");
            }
        } while (name.isEmpty());

        long hargasatuan = readLong(scanner, "Harga per unit (Rp): ", 0, Long.MAX_VALUE);
        long ongkir = readLong(scanner, "Ongkir (Rp): ", 0, Long.MAX_VALUE);
        long biayaadmin = readLong(scanner, "Biaya admin (Rp): ", 0, Long.MAX_VALUE);
        return new Offer(name, hargasatuan, ongkir, biayaadmin);
    }

    /** Menampilkan total seluruh penawaran dan supplier dengan biaya paling rendah. */
    private static void compareOffers(String itemName, Offer[] offers, int count, int quantity) {
        if (count == 0) {
            System.out.println("Belum ada penawaran. Tambahkan supplier terlebih dahulu.");
            return;
        }

        int cheapestIndex = -1;
        long cheapestTotal = Long.MAX_VALUE;
        System.out.println("\nPerbandingan penawaran untuk " + itemName + " (" + quantity + " unit):");
        for (int i = 0; i < count; i++) {
            Offer offer = offers[i];
            long total;
            try {
                total = offer.total(quantity);
            } catch (ArithmeticException e) {
                System.out.println(offer.supplier + ": total terlalu besar untuk dihitung.");
                continue;
            }
            long goodsTotal = total - offer.ongkir - offer.biayaadmin;
            System.out.println((i + 1) + ". " + offer.supplier
                    + " | barang " + rupiah(goodsTotal)
                    + " | ongkir " + rupiah(offer.ongkir)
                    + " | admin " + rupiah(offer.biayaadmin)
                    + " | total " + rupiah(total));
            if (total < cheapestTotal) {
                cheapestIndex = i;
                cheapestTotal = total;
            }
        }
        if (cheapestIndex < 0) {
            System.out.println("Tidak ada total penawaran yang dapat dihitung karena nilainya terlalu besar.");
        } else {
            System.out.println("Rekomendasi biaya terendah: " + offers[cheapestIndex].supplier
                    + " (" + rupiah(cheapestTotal) + ")");
        }
    }

    /** Membesarkan array satu dimensi saat pengguna menambahkan lebih dari lima supplier. */
    private static Offer[] growOffers(Offer[] current) {
        Offer[] expanded = new Offer[current.length * 2];
        for (int i = 0; i < current.length; i++) {
            expanded[i] = current[i];
        }
        return expanded;
    }

    private static int readInt(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int value = Integer.parseInt(scanner.nextLine().trim());
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // Tampilkan pesan validasi di bawah.
            }
            System.out.println("Masukkan angka antara " + min + " dan " + max + ".");
        }
    }

    private static long readLong(Scanner scanner, String prompt, long min, long max) {
        while (true) {
            System.out.print(prompt);
            try {
                long value = Long.parseLong(scanner.nextLine().trim());
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // Tampilkan pesan validasi di bawah.
            }
            System.out.println("Masukkan angka bulat tidak negatif yang valid.");
        }
    }

    private static String rupiah(long amount) {
        return NumberFormat.getCurrencyInstance(new Locale("id", "ID")).format(amount);
    }
}
