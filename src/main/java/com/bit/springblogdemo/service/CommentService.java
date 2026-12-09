package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.request.CommentAddRequest;
import com.bit.springblogdemo.pojo.response.CommentInfoResponse;

import java.util.List;

/**
 * 博客评论业务服务接口
 *
 * <p>提供博客评论列表查询、发表评论与逻辑删除本人评论等核心能力。</p>
 */
public interface CommentService {

    /**
     * 查询指定博客下的未删除评论列表（按创建时间升序排列，批量关联评论人名称）
     *
     * @param blogId 博客主键 ID
     * @return 评论响应对象列表
     */
    List<CommentInfoResponse> listByBlogId(Integer blogId);

    /**
     * 在指定博客下发表新评论（作者强制绑定当前登录用户）
     *
     * @param request 发表评论请求参数
     * @return 入库后的完整评论响应对象
     */
    CommentInfoResponse addComment(CommentAddRequest request);

    /**
     * 逻辑删除本人发表的评论（非本人操作将抛出 403 越权异常）
     *
     * @param commentId 待删除评论主键 ID
     * @return 是否删除成功
     */
    Boolean deleteComment(Integer commentId);
}
