package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.response.TagResponse;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface TagService {

    List<TagResponse> listTags(boolean onlyUsed);

    void syncBlogTags(Integer blogId, List<String> rawTags);

    Map<Integer, List<TagResponse>> getTagsByBlogIds(Collection<Integer> blogIds);

    List<Integer> listBlogIdsByTagId(Integer tagId);
}
