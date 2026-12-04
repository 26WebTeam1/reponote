package team.ft.reponote.project.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

// Analysis APIs use text IDs; the existing projects primary key is a BIGINT.
@Converter
public class ProjectIdConverter implements AttributeConverter<String, Long> {
  public Long convertToDatabaseColumn(String value) { return value == null ? null : Long.valueOf(value); }
  public String convertToEntityAttribute(Long value) { return value == null ? null : value.toString(); }
}
