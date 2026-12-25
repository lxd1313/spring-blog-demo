package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.pojo.request.AddBlogRequest;
import com.bit.springblogdemo.pojo.request.UpBlogParam;
import com.bit.springblogdemo.pojo.response.BlogArchiveResponse;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.pojo.response.PageResponse;
import com.bit.springblogdemo.service.BlogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/blog")
public class BlogController {

    @Autowired
    private BlogService blogService;

    @GetMapping("/getList")
    public List<BlogInfoResponse> getList() {
        return blogService.getList();
    }

    @GetMapping("/getPage")
    public PageResponse<BlogInfoResponse> getPage(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "6") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "false") Boolean mine,
            @RequestParam(required = false) Integer authorId,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) Integer tagId,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        return blogService.getPage(pageNum, pageSize, keyword, mine, authorId, categoryId, tagId, sort, year, month);
    }

    @GetMapping("/getBlogDetail")
    public BlogInfoResponse getBlogDetail(@NotNull(message = "博客ID不能为空") Integer blogId, HttpServletRequest request) {
        return blogService.getBlogDetail(blogId, resolveViewerKey(request));
    }

    /**
     * 获取全站或指定作者/分类/标签的时间归档视图（按年->月分组，游客可访问）
     */
    @GetMapping("/archive")
    public BlogArchiveResponse getArchive(
            @RequestParam(required = false) Integer authorId,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) Integer tagId) {
        return blogService.getArchive(authorId, categoryId, tagId);
    }

    private String resolveViewerKey(HttpServletRequest request) {
        Integer currentUserId = UserContext.get();
        if (currentUserId != null) {
            return "u:" + currentUserId;
        }
        if (request == null) {
            return "ip:unknown";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return "ip:" + forwarded.split(",")[0].trim();
        }
        return "ip:" + request.getRemoteAddr();
    }

    @PostMapping("/addBlog")
    public Boolean addBlog(@Validated @RequestBody AddBlogRequest addBlogRequest){
        log.info("添加博客: {}", addBlogRequest);
        return blogService.addBlog(addBlogRequest);
    }

    /**
     * 更新博客
     */
    @RequestMapping("/update")
    public Boolean updateBlog(@Validated @RequestBody UpBlogParam upBlogParam) {
        log.info("updateBlog 接收参数：" + upBlogParam);
        return blogService.update(upBlogParam);
    }

    /**
     * 删除博客（逻辑删除）
     */
    @RequestMapping("/delete")
    public Boolean deleteBlog(@NotNull Integer blogId) {
        log.info("deleteBlog 接收参数：" + blogId);
        return blogService.delete(blogId);
    }
}
