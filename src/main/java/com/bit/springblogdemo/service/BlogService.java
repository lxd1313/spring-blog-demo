package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.request.BlogAddRequest;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;

import java.util.List;

public interface BlogService {
    List<BlogInfoResponse> getList();

    BlogInfoResponse getBlogDetail(Integer blogId);

    Integer addBlog(BlogAddRequest blogAddRequest);
}