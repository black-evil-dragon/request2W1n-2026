package com.request2w1n.core.mappers;

/*
 * Маппер для чтения, когда все представления совпадают (одно DTO на всё)
 * */
public interface SimpleDataMapper<E, Dto> extends
    DataMapper<E, Dto, Dto, Dto> {
}
