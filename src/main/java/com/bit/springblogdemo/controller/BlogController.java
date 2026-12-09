package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.pojo.request.BlogAddRequest;
import com.bit.springblogdemo.pojo.request.BlogUpdateRequest;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.service.BlogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 博客模块 HTTP 接口控制器
 *
 * <p>提供博客列表、博客详情、发布、编辑及逻辑删除接口；
 * 所有返回值均由全局 {@code ResponseAdvice} 自动封装为统一 {@code Result} 结构。</p>
 */
@RestController
@RequestMapping("/blog")
public class BlogController {

    /** 博客核心业务服务 */
    private final BlogService blogService;

    /**
     * 构造方法注入博客服务
     *
     * @param blogService 博客业务服务
     */
    @Autowired
    public BlogController(BlogService blogService) {
        this.blogService = blogService;
    }

    /**
     * 获取全部未删除博客列表（按主键降序排列）
     *
     * @return 博客信息响应列表
     */
    @GetMapping("/getList")
    public List<BlogInfoResponse> getList() {
        return blogService.getList();
    }

    /**
     * 获取单篇博客详情
     *
     * @param blogId 博客主键 ID（必填）
     * @return 博客完整详情响应对象
     */
    @GetMapping("/getBlogDetail")
    public BlogInfoResponse getBlogDetail(
            @RequestParam(value = "blogId", required = false)
            @NotNull(message = "博客ID不能为空") Integer blogId) {
        return blogService.getBlogDetail(blogId);
    }

    /**
     * 发布新博客
     *
     * @param request 新增博客请求体（仅包含标题与正文，作者由服务端从登录态获取）
     * @return 新建博客的主键 ID
     */
    @PostMapping("/add")
    public Integer add(@Valid @RequestBody BlogAddRequest request) {
        return blogService.addBlog(request);
    }

    /**
     * 编辑本人发布的博客
     *
     * @param request 编辑博客请求体（含博客 ID、新标题与新正文）
     * @return 是否更新成功
     */
    @PostMapping("/update")
    public Boolean update(@Valid @RequestBody BlogUpdateRequest request) {
        return blogService.updateBlog(request);
    }

    /**
     * 逻辑删除本人发布的博客
     *
     * @param blogId 待删除博客主键 ID（必填）
     * @return 是否删除成功
     */
    @PostMapping("/delete")
    public Boolean delete(
            @RequestParam(value = "blogId", required = false)
            @NotNull(message = "博客ID不能为空") Integer blogId) {
        return blogService.deleteBlog(blogId);
    }
}
