package com.bestpay.store.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.time.LocalDate;
import java.util.List;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** ["2026-12-25", ...] 형식 */
@Converter
public class HolidaysConverter implements AttributeConverter<List<LocalDate>, String> {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    @Override
    public String convertToDatabaseColumn(List<LocalDate> holidays) {
        return MAPPER.writeValueAsString(holidays);
    }

    @Override
    public List<LocalDate> convertToEntityAttribute(String json) {
        return MAPPER.readValue(json, new TypeReference<List<LocalDate>>() {
        });
    }
}
