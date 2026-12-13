package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.request.AddBlogRequest;
import com.bit.springblogdemo.pojo.request.UpBlogParam;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;

import java.util.List;

public interface BlogService {
    List<BlogInfoResponse> getList();

    BlogInfoResponse getBlogDetail(Integer blogId);

    Boolean addBlog(AddBlogRequest addBlogRequest);

    Boolean update(UpBlogParam upBlogParam);

    Boolean delete(Integer blogId);
}
