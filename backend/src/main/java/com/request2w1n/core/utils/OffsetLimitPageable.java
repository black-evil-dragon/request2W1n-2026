package com.request2w1n.core.utils;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Pageable по offset/limit — для случаев, когда клиент присылает не номер страницы, а смещение.
 */
@RequiredArgsConstructor
public class OffsetLimitPageable implements Pageable {
    private final int limit;
    private final int offset;
    private final Sort sort;

    @Override public int getPageNumber() {
        return offset / limit;
    }

    @Override public int getPageSize() {
        return limit;
    }

    @Override public long getOffset() {
        return offset;
    }

    @Override public Sort getSort() {
        return sort;
    }

    @Override public Pageable next() {
        return new OffsetLimitPageable(offset + limit, limit, sort);
    }

    @Override public Pageable previousOrFirst() {
        return new OffsetLimitPageable(Math.max(offset - limit, 0), limit, sort);
    }

    @Override public Pageable first() {
        return new OffsetLimitPageable(0, limit, sort);
    }

    @Override public Pageable withPage(int pageNumber) {
        return new OffsetLimitPageable(pageNumber * limit, limit, sort);
    }

    @Override public boolean hasPrevious() {
        return offset > 0;
    }
}
