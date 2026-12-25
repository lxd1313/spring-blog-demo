package com.bit.springblogdemo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bit.springblogdemo.pojo.dataobject.TagInfo;
import com.bit.springblogdemo.pojo.response.TagResponse;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface TagMapper extends BaseMapper<TagInfo> {

    /**
     * 查询所有未删除标签及关联有效文章数（按热度倒序）
     */
    @Select("""
            SELECT t.id,
                   t.name,
                   COUNT(b.id) AS blogCount
            FROM tag_info t
            LEFT JOIN blog_tag bt ON bt.tag_id = t.id
            LEFT JOIN blog_info b ON b.id = bt.blog_id AND b.delete_flag = 0
            WHERE t.delete_flag = 0
            GROUP BY t.id, t.name
            ORDER BY blogCount DESC, t.id ASC
            """)
    List<TagResponse> selectTagListWithCount();
}
