package com.bit.springblogdemo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bit.springblogdemo.pojo.dataobject.CategoryInfo;
import com.bit.springblogdemo.pojo.response.CategoryResponse;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface CategoryMapper extends BaseMapper<CategoryInfo> {

    /**
     * 查询所有未删除分类及各自名下有效文章数
     */
    @Select("""
            SELECT c.id,
                   c.name,
                   c.slug,
                   c.description,
                   c.sort_order AS sortOrder,
                   COUNT(b.id) AS blogCount
            FROM category_info c
            LEFT JOIN blog_info b ON b.category_id = c.id AND b.delete_flag = 0
            WHERE c.delete_flag = 0
            GROUP BY c.id, c.name, c.slug, c.description, c.sort_order
            ORDER BY c.sort_order ASC, c.id ASC
            """)
    List<CategoryResponse> selectCategoryListWithCount();
}
