package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.pojo.request.AddBlogRequest;
import com.bit.springblogdemo.pojo.request.UpBlogParam;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.service.BlogService;
import jakarta.validation.Valid;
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

    @GetMapping("/getBlogDetail")
    public BlogInfoResponse getBlogDetail(@NotNull(message = "博客ID不能为空") Integer blogId) {
        return blogService.getBlogDetail(blogId);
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
