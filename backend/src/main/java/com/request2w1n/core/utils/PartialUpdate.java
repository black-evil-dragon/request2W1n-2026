package com.request2w1n.core.utils;

/**
 * Интерфейс-маркер для DTO частичного обновления (PATCH) на базе Java Records.
 * Позволяет проверить, пришли ли в запросе хоть какие-то данные.
 * <p>
 * <b>Важно:</b> применяется только к Java {@link Record}.
 */
public interface PartialUpdate {
    /**
     * Проверяет, равны ли все поля рекорда null.
     * Если все поля пустые, метод вернет true. Это позволяет сервису пропустить
     * лишние вызовы маппера и базы данных.
     *
     * @return {@code true}, если все поля равны null; {@code false}, если есть хотя бы одно значение
     */
    default boolean isEmpty() {
        Record record = (Record) this;
        return java.util.Arrays.stream(record.getClass().getRecordComponents())
            .allMatch(component -> {
                try {
                    Object value = component.getAccessor().invoke(record);
                    return value == null;
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
    }
}