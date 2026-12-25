package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.mapper.BlogTagMapper;
import com.bit.springblogdemo.mapper.TagMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogTag;
import com.bit.springblogdemo.pojo.dataobject.TagInfo;
import com.bit.springblogdemo.pojo.response.TagResponse;
import com.bit.springblogdemo.service.TagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TagServiceImpl implements TagService {

    public static final int MAX_TAGS_PER_BLOG = 5;
    public static final int MAX_TAG_LENGTH = 30;

    @Autowired
    private TagMapper tagMapper;

    @Autowired
    private BlogTagMapper blogTagMapper;

    @Override
    public List<TagResponse> listTags(boolean onlyUsed) {
        List<TagResponse> all = tagMapper.selectTagListWithCount();
        if (!onlyUsed) {
            return all;
        }
        return all.stream()
                .filter(t -> t.getBlogCount() != null && t.getBlogCount() > 0)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncBlogTags(Integer blogId, List<String> rawTags) {
        if (blogId == null) {
            return;
        }
        List<String> normalized = normalizeTagNames(rawTags);

        // 先清除旧关联，再按最新标签集合重建
        blogTagMapper.delete(new LambdaQueryWrapper<BlogTag>().eq(BlogTag::getBlogId, blogId));
        if (normalized.isEmpty()) {
            return;
        }

        // 查找已有标签（忽略大小写匹配，兼容 MySQL utf8mb4_0900_ai_ci 唯一约束）
        List<TagInfo> existingTags = tagMapper.selectList(new LambdaQueryWrapper<TagInfo>()
                .eq(TagInfo::getDeleteFlag, Constant.UNDELETED)
                .in(TagInfo::getName, normalized));

        Map<String, TagInfo> byLowerName = existingTags.stream()
                .collect(Collectors.toMap(
                        t -> t.getName().toLowerCase(Locale.ROOT),
                        Function.identity(),
                        (a, b) -> a
                ));

        for (String tagName : normalized) {
            String key = tagName.toLowerCase(Locale.ROOT);
            TagInfo tag = byLowerName.get(key);
            if (tag == null) {
                tag = getOrCreateTag(tagName);
                byLowerName.put(key, tag);
            }
            if (tag != null && tag.getId() != null) {
                BlogTag relation = new BlogTag();
                relation.setBlogId(blogId);
                relation.setTagId(tag.getId());
                blogTagMapper.insert(relation);
            }
        }
    }

    @Override
    public Map<Integer, List<TagResponse>> getTagsByBlogIds(Collection<Integer> blogIds) {
        if (blogIds == null || blogIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Integer> ids = blogIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }

        List<BlogTag> relations = blogTagMapper.selectList(new LambdaQueryWrapper<BlogTag>()
                .in(BlogTag::getBlogId, ids)
                .orderByAsc(BlogTag::getId));
        if (relations.isEmpty()) {
            return Collections.emptyMap();
        }

        Set<Integer> tagIds = relations.stream()
                .map(BlogTag::getTagId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (tagIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<Integer, TagInfo> tagMap = tagMapper.selectList(new LambdaQueryWrapper<TagInfo>()
                        .eq(TagInfo::getDeleteFlag, Constant.UNDELETED)
                        .in(TagInfo::getId, tagIds))
                .stream()
                .collect(Collectors.toMap(TagInfo::getId, Function.identity(), (a, b) -> a));

        Map<Integer, List<TagResponse>> result = new LinkedHashMap<>();
        for (BlogTag rel : relations) {
            TagInfo tagInfo = tagMap.get(rel.getTagId());
            if (tagInfo == null) {
                continue;
            }
            result.computeIfAbsent(rel.getBlogId(), k -> new ArrayList<>())
                    .add(new TagResponse(tagInfo.getId(), tagInfo.getName(), null));
        }
        return result;
    }

    @Override
    public List<Integer> listBlogIdsByTagId(Integer tagId) {
        if (tagId == null) {
            return Collections.emptyList();
        }
        return blogTagMapper.selectList(new LambdaQueryWrapper<BlogTag>()
                        .select(BlogTag::getBlogId)
                        .eq(BlogTag::getTagId, tagId))
                .stream()
                .map(BlogTag::getBlogId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    private List<String> normalizeTagNames(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String item : rawTags) {
            if (item == null) {
                continue;
            }
            String trimmed = item.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.length() > MAX_TAG_LENGTH) {
                throw new BlogException("单个标签长度不能超过 " + MAX_TAG_LENGTH + " 个字符");
            }
            String key = trimmed.toLowerCase(Locale.ROOT);
            unique.putIfAbsent(key, trimmed);
        }
        if (unique.size() > MAX_TAGS_PER_BLOG) {
            throw new BlogException("单篇文章最多添加 " + MAX_TAGS_PER_BLOG + " 个标签");
        }
        return new ArrayList<>(unique.values());
    }

    private TagInfo getOrCreateTag(String tagName) {
        TagInfo tag = new TagInfo();
        tag.setName(tagName);
        try {
            tagMapper.insert(tag);
            return tag;
        } catch (DuplicateKeyException e) {
            return tagMapper.selectOne(new LambdaQueryWrapper<TagInfo>()
                    .eq(TagInfo::getName, tagName)
                    .eq(TagInfo::getDeleteFlag, Constant.UNDELETED));
        }
    }
}
