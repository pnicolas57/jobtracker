package fr.jobtracker.offers;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;
import java.util.List;

/** Liste de textes stockée dans une colonne TEXT, séparée par « ; » (null si vide). */
@Converter
public class StringListConverter implements AttributeConverter<List<String>, String> {

    private static final String SEPARATOR = ";";

    @Override
    public String convertToDatabaseColumn(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return String.join(SEPARATOR, values.stream().map(v -> v.replace(SEPARATOR, ",").trim()).toList());
    }

    @Override
    public List<String> convertToEntityAttribute(String column) {
        if (column == null || column.isBlank()) {
            return List.of();
        }
        return Arrays.stream(column.split(SEPARATOR)).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
