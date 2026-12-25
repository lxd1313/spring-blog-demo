package com.bit.springblogdemo.pojo.response;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 统一分页响应结构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResponse<T> {

    private List<T> records;
    private long total;
    private long pageNum;
    private long pageSize;
    private long pages;
    private boolean hasNext;
    private boolean hasPrev;

    /**
     * 基于 MyBatis-Plus 分页结果构建前端分页响应
     */
    public static <T> PageResponse<T> of(IPage<?> page, List<T> records) {
        long current = page.getCurrent();
        long pages = page.getPages();
        return new PageResponse<>(
                records,
                page.getTotal(),
                current,
                page.getSize(),
                pages,
                current < pages,
                current > 1
        );
    }
}
