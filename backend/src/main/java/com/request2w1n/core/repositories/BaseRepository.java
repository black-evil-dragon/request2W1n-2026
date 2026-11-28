package com.request2w1n.core.repositories;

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
}
