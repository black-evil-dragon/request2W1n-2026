package com.request2w1n.core.mappers;


/*
* Базовый маппер для чтения
* */
public interface DataMapper<E, ItemDto> {
    ItemDto toItemDto(E entity);
}
