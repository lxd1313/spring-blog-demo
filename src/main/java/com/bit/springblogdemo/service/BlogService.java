package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.request.BlogAddRequest;
import com.bit.springblogdemo.pojo.request.BlogUpdateRequest;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;

import java.util.List;

/**
 * 博客核心业务服务接口
 *
 * <p>提供博客列表查询、详情查询、发布、编辑及逻辑删除等能力，
 * 并在写操作中强制校验当前登录态与资源归属权。</p>
 */
public interface BlogService {

    /**
     * 查询所有未删除的博客列表（按主键降序，批量关联作者信息与评论数）
     *
     * @return 博客响应对象列表
     */
    List<BlogInfoResponse> getList();

    /**
     * 根据博客 ID 查询未删除的博客详情
     *
     * @param blogId 博客主键 ID
     * @return 博客完整响应对象（含作者信息、评论数及归属标记）
     */
    BlogInfoResponse getBlogDetail(Integer blogId);

    /**
     * 发布新博客（作者 ID 强制绑定当前登录用户）
     *
     * @param request 新增博客请求参数
     * @return 新建成功的博客主键 ID
     */
    Integer addBlog(BlogAddRequest request);

    /**
     * 修改本人发布的博客（非本人操作将抛出 403 越权异常）
     *
     * @param request 编辑博客请求参数
     * @return 是否更新成功
     */
    Boolean updateBlog(BlogUpdateRequest request);

    /**
     * 逻辑删除本人发布的博客（非本人操作将抛出 403 越权异常）
     *
     * @param blogId 待删除博客主键 ID
     * @return 是否删除成功
     */
    Boolean deleteBlog(Integer blogId);
}
