package com.agri.contracts.common;

import lombok.Data;

import java.util.Collections;
import java.util.List;

/**
 * 统一分页结果
 */
@Data
public class PageResult<T> {

    private List<T> records;
    private long total;
    private long page;
    private long size;
    private long pages;
    private String sort;

    public static <T> PageResult<T> of(List<T> records, long total, long page, long size, String sort) {
        PageResult<T> result = new PageResult<>();
        result.records = records == null ? Collections.emptyList() : records;
        result.total = total;
        result.page = page;
        result.size = size;
        result.pages = size <= 0 ? 0 : (total + size - 1) / size;
        result.sort = sort;
        return result;
    }

    public static <T> PageResult<T> empty(long page, long size) {
        return of(Collections.emptyList(), 0, page, size, null);
    }
}
