package com.ecom.management.product.models;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class LegacyTimestampConverter implements AttributeConverter<Instant, String> {
    private static final DateTimeFormatter DATABASE_FORMAT =
            new DateTimeFormatterBuilder().appendInstant(3).toFormatter();

    @Override
    public String convertToDatabaseColumn(Instant value) {
        return value == null ? null : DATABASE_FORMAT.format(value);
    }

    @Override
    public Instant convertToEntityAttribute(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ignored) {
            try {
                return Instant.ofEpochMilli(Long.parseLong(value));
            } catch (NumberFormatException ignoredEpoch) {
                try {
                    return LocalDateTime.parse(value.replace(' ', 'T'))
                            .toInstant(ZoneOffset.UTC);
                } catch (DateTimeParseException exception) {
                    throw new IllegalArgumentException("Unsupported timestamp value: " + value, exception);
                }
            }
        }
    }
}
