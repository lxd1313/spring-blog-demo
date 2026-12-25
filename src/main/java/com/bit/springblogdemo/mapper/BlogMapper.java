package com.bit.springblogdemo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import lombok.Data;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface BlogMapper extends BaseMapper<BlogInfo> {

    /**
     * 原子递增阅读量，避免并发读写丢失更新；显式保持 update_time 不变，防止浏览误刷文章更新时间
     */
    @Update("UPDATE blog_info SET view_count = COALESCE(view_count, 0) + 1, update_time = update_time WHERE id = #{blogId} AND delete_flag = 0")
    int incrementViewCount(@Param("blogId") Integer blogId);

    /**
     * 一次性聚合统计指定作者的有效文章数、总阅读量与累计字数
     */
    @Select("""
            SELECT COUNT(*) AS blogCount,
                   COALESCE(SUM(view_count), 0) AS totalViews,
                   COALESCE(SUM(word_count), 0) AS totalWords
            FROM blog_info
            WHERE user_id = #{userId} AND delete_flag = 0
            """)
    AuthorBlogStats selectAuthorStats(@Param("userId") Integer userId);

    @Data
    class AuthorBlogStats {
        private Long blogCount;
        private Long totalViews;
        private Long totalWords;
    }
}
