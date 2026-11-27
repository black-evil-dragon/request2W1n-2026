package com.request2w1n.core.mappers;

/*
 * Базовый маппер для создания
 * */
public interface CreatableMapper<E, CreateDto> {
    E toEntity(CreateDto createDto);
}
