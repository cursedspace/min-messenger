package com.messenger.server.validation;

import java.lang.reflect.Field;

public final class ReflectionValidator {

    private ReflectionValidator() {
    }

    public static void validate(Object object) {
        if (object == null) {
            return;
        }
        for (Field field : object.getClass().getDeclaredFields()) {
            if (!field.isAnnotationPresent(NotBlank.class)) {
                continue;
            }
            field.setAccessible(true);
            Object value;
            try {
                value = field.get(object);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Не удалось проверить поле " + field.getName(), e);
            }
            if (value == null || value.toString().isBlank()) {
                throw new IllegalArgumentException(field.getAnnotation(NotBlank.class).message());
            }
        }
    }
}
