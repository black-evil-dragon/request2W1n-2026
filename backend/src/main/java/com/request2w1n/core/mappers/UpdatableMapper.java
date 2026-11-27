package com.request2w1n.core.mappers;

import org.mapstruct.MappingTarget;

/*
 * Базовый маппер для обновления
 * */
public interface UpdatableMapper<E, UpdateDto> {
    E updateEntity(UpdateDto updateDto, @MappingTarget E entity);
}
