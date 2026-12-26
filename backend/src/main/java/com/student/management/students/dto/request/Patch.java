package com.student.management.students.dto.request;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.*;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Omitted property: no Patch. Explicit null: Patch(null). Never coerce e.g. 1 to true. */
@JsonDeserialize(using = Patch.Reader.class)
public record Patch<T>(T value) {
    public static final class Reader extends ValueDeserializer<Patch<?>> {
        private final JavaType type;

        public Reader() { this(null); }
        private Reader(JavaType type) { this.type = type; }

        @Override
        public Reader createContextual(DeserializationContext context, BeanProperty property) {
            return new Reader(property.getType().containedType(0));
        }

        @Override
        public Patch<?> getAbsentValue(DeserializationContext context) { return null; }

        @Override
        public Patch<?> getNullValue(DeserializationContext context) { return new Patch<>(null); }

        @Override
        public Patch<?> deserialize(JsonParser parser, DeserializationContext context) {
            JsonNode node = context.readTree(parser);
            Class<?> target = type.getRawClass();
            boolean valid = target == Boolean.class ? node.isBoolean()
                    : target == Long.class ? node.isIntegralNumber()
                    : target == BigDecimal.class ? node.isNumber()
                    : target == List.class ? node.isArray()
                    : target == String.class || target == LocalDate.class || target.isEnum() ? node.isString()
                    : node.isObject();
            if (!valid) throw DatabindException.from(parser, "Invalid profile field type.");
            return new Patch<>(context.readTreeAsValue(node, type));
        }
    }
}
