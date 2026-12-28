package com.agri.contracts.common;

import lombok.Data;

/**
 * 统一分页/排序/关键字查询参数
 * sort 形如 "createTime,desc"，由各服务白名单映射到数据库列，防止 SQL 注入
 */
@Data
public class PageQuery {

    private Integer page = 1;
    private Integer size = 10;
    private String sort;
    private String keyword;

    public int safePage() {
        return page == null || page < 1 ? 1 : Math.min(page, 10000);
    }

    public int safeSize() {
        return size == null || size < 1 ? 10 : Math.min(size, 200);
    }

    /**
     * 解析排序，非法或不存在时返回默认排序
     *
     * @param allowed 字段白名单，key 为接口字段名，value 为数据库列名
     * @param defaultSort 默认排序（字段名,方向）
     */
    public String resolveSort(java.util.Map<String, String> allowed, String defaultSort) {
        if (sort == null || sort.trim().isEmpty()) {
            return mapSort(defaultSort, allowed);
        }
        String mapped = mapSort(sort, allowed);
        return mapped == null ? mapSort(defaultSort, allowed) : mapped;
    }

    private String mapSort(String raw, java.util.Map<String, String> allowed) {
        if (raw == null) {
            return null;
        }
        String[] parts = raw.split(",");
        String field = parts[0].trim();
        String column = allowed.get(field);
        if (column == null) {
            return null;
        }
        String dir = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim()) ? "asc" : "desc";
        return column + " " + dir;
    }
}
