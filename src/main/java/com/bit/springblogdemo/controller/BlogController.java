package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.pojo.request.BlogAddRequest;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.service.BlogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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
    public Integer addBlog(@Valid @RequestBody BlogAddRequest blogAddRequest){
        return blogService.addBlog(blogAddRequest);
    }

}