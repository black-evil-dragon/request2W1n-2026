package com.request2w1n.core.mappers;


/*
* Базовый маппер для чтения
* */
public interface DataMapper<E, DetailDto, ItemDto, MinDto> {
    DetailDto toDetailDto(E entity);
    ItemDto toItemDto(E entity);
    MinDto toMinDto(E entity);
}
