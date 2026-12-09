package com.bit.springblogdemo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bit.springblogdemo.pojo.dataobject.CommentInfo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 评论数据访问层 Mapper 接口
 *
 * <p>继承 MyBatis-Plus {@link BaseMapper} 获得标准 CRUD 与逻辑删除能力，
 * 并提供按博客 ID 集合批量聚合未删除评论数的查询方法，避免博客列表接口发生 N+1 查询。</p>
 */
public interface CommentMapper extends BaseMapper<CommentInfo> {

    /**
     * 按博客 ID 集合批量统计各博客的未删除评论数量
     *
     * <p>调用方须保证 {@code blogIds} 非空，避免生成空的 {@code IN ()} 子句。</p>
     *
     * @param blogIds 博客主键 ID 集合
     * @return 每条记录包含 {@code blogId} 与 {@code commentCount} 的聚合结果列表
     */
    @Select("<script>"
            + "SELECT blog_id AS blogId, COUNT(1) AS commentCount "
            + "FROM comment_info "
            + "WHERE delete_flag = 0 AND blog_id IN "
            + "<foreach collection='blogIds' item='blogId' open='(' separator=',' close=')'>"
            + "#{blogId}"
            + "</foreach> "
            + "GROUP BY blog_id"
            + "</script>")
    List<Map<String, Object>> countByBlogIds(@Param("blogIds") Collection<Integer> blogIds);
}
