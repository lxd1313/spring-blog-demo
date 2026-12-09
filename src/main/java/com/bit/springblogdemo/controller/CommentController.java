package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.pojo.request.CommentAddRequest;
import com.bit.springblogdemo.pojo.response.CommentInfoResponse;
import com.bit.springblogdemo.service.CommentService;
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
 * 博客评论模块 HTTP 接口控制器
 *
 * <p>提供按博客查询评论列表、发表评论及逻辑删除本人评论接口；
 * 所有返回值均由全局 {@code ResponseAdvice} 自动封装为统一 {@code Result} 结构。</p>
 */
@RestController
@RequestMapping("/comment")
public class CommentController {

    /** 评论核心业务服务 */
    private final CommentService commentService;

    /**
     * 构造方法注入评论服务
     *
     * @param commentService 评论业务服务
     */
    @Autowired
    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    /**
     * 获取指定博客下的未删除评论列表（按创建时间升序）
     *
     * @param blogId 博客主键 ID（必填）
     * @return 评论响应对象列表
     */
    @GetMapping("/list")
    public List<CommentInfoResponse> list(
            @RequestParam(value = "blogId", required = false)
            @NotNull(message = "博客ID不能为空") Integer blogId) {
        return commentService.listByBlogId(blogId);
    }

    /**
     * 发表新评论
     *
     * @param request 发表评论请求体（含博客 ID 与评论正文，评论人由服务端从登录态获取）
     * @return 入库后的完整评论响应对象
     */
    @PostMapping("/add")
    public CommentInfoResponse add(@Valid @RequestBody CommentAddRequest request) {
        return commentService.addComment(request);
    }

    /**
     * 逻辑删除本人发表的评论
     *
     * @param commentId 待删除评论主键 ID（必填）
     * @return 是否删除成功
     */
    @PostMapping("/delete")
    public Boolean delete(
            @RequestParam(value = "commentId", required = false)
            @NotNull(message = "评论ID不能为空") Integer commentId) {
        return commentService.deleteComment(commentId);
    }
}
