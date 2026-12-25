package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.request.AddBlogRequest;
import com.bit.springblogdemo.pojo.request.UpBlogParam;
import com.bit.springblogdemo.pojo.response.BlogArchiveResponse;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.pojo.response.PageResponse;

import java.util.List;

public interface BlogService {
    List<BlogInfoResponse> getList();

    default PageResponse<BlogInfoResponse> getPage(Integer pageNum, Integer pageSize, String keyword, Boolean mine, Integer authorId) {
        return getPage(pageNum, pageSize, keyword, mine, authorId, null, null, null, null, null);
    }

    PageResponse<BlogInfoResponse> getPage(
            Integer pageNum,
            Integer pageSize,
            String keyword,
            Boolean mine,
            Integer authorId,
            Integer categoryId,
            Integer tagId,
            String sort,
            Integer year,
            Integer month
    );

    default BlogInfoResponse getBlogDetail(Integer blogId) {
        return getBlogDetail(blogId, null);
    }

    BlogInfoResponse getBlogDetail(Integer blogId, String viewerKey);

    BlogArchiveResponse getArchive(Integer authorId, Integer categoryId, Integer tagId);

    Boolean addBlog(AddBlogRequest addBlogRequest);

    Boolean update(UpBlogParam upBlogParam);

    Boolean delete(Integer blogId);
}
