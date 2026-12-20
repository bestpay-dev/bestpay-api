package com.bestpay.store.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** {"MON":{"open":"09:00","close":"21:00"},"SUN":null} 형식. null은 휴무 */
@Converter
public class BusinessHoursConverter implements AttributeConverter<Map<Weekday, DayHours>, String> {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    @Override
    public String convertToDatabaseColumn(Map<Weekday, DayHours> hours) {
        return MAPPER.writeValueAsString(hours);
    }

    @Override
    public Map<Weekday, DayHours> convertToEntityAttribute(String json) {
        Map<Weekday, DayHours> stored = MAPPER.readValue(json, new TypeReference<LinkedHashMap<Weekday, DayHours>>() {
        });
        // MySQL JSON은 키 순서를 바꿔 저장하므로 월요일부터 다시 정렬한다.
        Map<Weekday, DayHours> week = new EnumMap<>(Weekday.class);
        week.putAll(stored);
        return week;
    }
}
