package com.heavenage.profile.utils;

public final class UsernameSanitizer {

    private UsernameSanitizer() {}

    /**
     * Очищает строку:
     * - удаляет кириллицу
     * - удаляет спецсимволы
     * - схлопывает пробелы
     * - обрезает пробелы по краям
     */
    public static String sanitize(String input) {
        if (input == null)
            return "";

        return input
                // заменяем всё кроме латиницы, цифр, пробела, _ и -
                .replaceAll("[^a-zA-Z0-9 _-]", "")
                // схлопываем несколько пробелов в один
                .replaceAll("\\s+", " ")
                // обрезаем пробелы по краям
                .trim();
    }
}

