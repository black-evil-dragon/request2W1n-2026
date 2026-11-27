package com.request2w1n.core.repositorues;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.Optional;
import java.util.function.Function;

/**
 * Базовый репозиторий с расширенными возможностями Spring Data JPA.
 * Добавляет методы для безопасного извлечения сущностей из {@link Optional} с выбросом кастомных исключений.
 * Поддерживает спецификации (динамическую фильтрацию).
 *
 * @param <T>  тип сущности базы данных
 * @param <ID> тип ID сущности
 */
@NoRepositoryBean
public interface BaseRepository<T, ID> extends JpaRepository<T, ID>, JpaSpecificationExecutor<T> {

    /**
     * Ищет сущность по ID или выбрасывает исключение, если она не найдена.
     *
     * @param id               идентификатор сущности
     * @param exceptionFactory фабрика для создания исключения по строковому ID
     * @return сущность из базы данных
     */
    default T findByIdOrThrow(ID id, Function<String, ? extends RuntimeException> exceptionFactory) {
        return findById(id).orElseThrow(() -> exceptionFactory.apply(String.valueOf(id)));
    }

    /**
     * Извлекает значение из Optional или выбрасывает исключение, инициализированное ID сущности.
     * Подходит для обработки результатов кастомных методов поиска.
     */
    default <R> R wrapOptionalOrThrow(Optional<R> optional, ID id, Function<String, ? extends RuntimeException> exceptionFactory) {
        return optional.orElseThrow(() -> exceptionFactory.apply(String.valueOf(id)));
    }

    /**
     * Извлекает значение из Optional или выбрасывает исключение, инициализированное строковым аргументом.
     * Подходит, когда вместо ID нужно передать другое поле (например, email, slug или username).
     */
    default <R> R wrapOptionalOrThrow(Optional<R> optional, String arg, Function<String, ? extends RuntimeException> exceptionFactory) {
        return optional.orElseThrow(() -> exceptionFactory.apply(arg));
    }
}
