package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.common.utils.BeanTransfer;
import com.bit.springblogdemo.common.utils.MarkdownUtils;
import com.bit.springblogdemo.common.utils.ViewCountThrottle;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.dataobject.CategoryInfo;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.AddBlogRequest;
import com.bit.springblogdemo.pojo.request.UpBlogParam;
import com.bit.springblogdemo.pojo.response.BlogArchiveResponse;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.pojo.response.BlogNavItem;
import com.bit.springblogdemo.pojo.response.PageResponse;
import com.bit.springblogdemo.pojo.response.TagResponse;
import com.bit.springblogdemo.service.BlogService;
import com.bit.springblogdemo.service.CategoryService;
import com.bit.springblogdemo.service.TagService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 博客业务服务实现类
 */
@Slf4j
@Service("blogService")
public class BlogServiceImpl implements BlogService {

    @Autowired
    private BlogMapper blogMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private TagService tagService;

    @Autowired
    private ViewCountThrottle viewCountThrottle;

    @Override
    public BlogInfoResponse getBlogDetail(Integer blogId, String viewerKey) {
        BlogInfo blogInfo = blogMapper.selectOne(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getId, blogId)
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED));
        if (blogInfo == null) {
            return null;
        }

        // 防刷窗口内不重复递增，否则原子自增并同步返回值
        if (viewCountThrottle.shouldIncrement(viewerKey, blogId)) {
            blogMapper.incrementViewCount(blogId);
            int currentViews = blogInfo.getViewCount() == null ? 0 : blogInfo.getViewCount();
            blogInfo.setViewCount(currentViews + 1);
        }

        BlogInfoResponse response = toResponseWithMeta(List.of(blogInfo)).get(0);
        response.setPrevBlog(findPrevBlog(blogInfo));
        response.setNextBlog(findNextBlog(blogInfo));
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean addBlog(AddBlogRequest addBlogRequest) {
        // 强制绑定当前登录用户，避免信任前端传入的 userId 造成越权冒充发布
        Integer currentUserId = UserContext.require();
        categoryService.validateCategoryExists(addBlogRequest.getCategoryId());

        LocalDateTime now = LocalDateTime.now().withNano(0);
        BlogInfo blogInfo = BeanTransfer.trans(addBlogRequest);
        blogInfo.setUserId(currentUserId);
        blogInfo.setTitle(addBlogRequest.getTitle().trim());
        blogInfo.setSummary(MarkdownUtils.buildSummary(addBlogRequest.getSummary(), addBlogRequest.getContent()));
        blogInfo.setWordCount(MarkdownUtils.countWords(addBlogRequest.getContent()));
        blogInfo.setViewCount(0);
        blogInfo.setCreateTime(now);
        blogInfo.setUpdateTime(now);

        blogMapper.insert(blogInfo);
        if (addBlogRequest.getTags() != null && !addBlogRequest.getTags().isEmpty()) {
            tagService.syncBlogTags(blogInfo.getId(), addBlogRequest.getTags());
        }
        return true;
    }

    /**
     * 查询所有未删除的博客列表（按发布时间/主键倒序）
     */
    @Override
    public List<BlogInfoResponse> getList() {
        List<BlogInfo> blogInfos = blogMapper.selectList(new LambdaQueryWrapper<BlogInfo>()
                .select(BlogInfo.class, info -> !"content".equals(info.getColumn()))
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED)
                .orderByDesc(BlogInfo::getCreateTime)
                .orderByDesc(BlogInfo::getId));
        return toResponseWithMeta(blogInfos);
    }

    @Override
    public PageResponse<BlogInfoResponse> getPage(
            Integer pageNum,
            Integer pageSize,
            String keyword,
            Boolean mine,
            Integer authorId,
            Integer categoryId,
            Integer tagId,
            String sort,
            Integer year,
            Integer month) {
        int currentPage = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(Constant.MAX_PAGE_SIZE, Math.max(1, pageSize == null ? Constant.DEFAULT_PAGE_SIZE : pageSize));

        LambdaQueryWrapper<BlogInfo> wrapper = new LambdaQueryWrapper<BlogInfo>()
                // 列表页仅返回摘要与字数，不查询 TEXT 正文大字段以降低网络与数据库 I/O
                .select(BlogInfo.class, info -> !"content".equals(info.getColumn()))
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED);

        if (Boolean.TRUE.equals(mine)) {
            Integer currentUserId = UserContext.get();
            if (currentUserId == null) {
                throw new BlogException("请先登录查看我的文章");
            }
            wrapper.eq(BlogInfo::getUserId, currentUserId);
        } else if (authorId != null) {
            wrapper.eq(BlogInfo::getUserId, authorId);
        }

        if (categoryId != null) {
            wrapper.eq(BlogInfo::getCategoryId, categoryId);
        }

        if (tagId != null) {
            List<Integer> taggedBlogIds = tagService.listBlogIdsByTagId(tagId);
            if (taggedBlogIds.isEmpty()) {
                return emptyPage(currentPage, size);
            }
            wrapper.in(BlogInfo::getId, taggedBlogIds);
        }

        applyTimeFilter(wrapper, year, month);

        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            List<Integer> matchedAuthorIds = userMapper.selectList(
                            new LambdaQueryWrapper<UserInfo>()
                                    .select(UserInfo::getId)
                                    .eq(UserInfo::getDeleteFlag, Constant.UNDELETED)
                                    .and(u -> u.like(UserInfo::getUserName, kw).or().like(UserInfo::getNickname, kw)))
                    .stream()
                    .map(UserInfo::getId)
                    .toList();

            wrapper.and(w -> {
                w.like(BlogInfo::getTitle, kw)
                        .or().like(BlogInfo::getSummary, kw)
                        .or().like(BlogInfo::getContent, kw);
                if (!matchedAuthorIds.isEmpty()) {
                    w.or().in(BlogInfo::getUserId, matchedAuthorIds);
                }
            });
        }

        applySort(wrapper, sort);

        Page<BlogInfo> page = blogMapper.selectPage(new Page<>(currentPage, size), wrapper);
        List<BlogInfoResponse> responses = toResponseWithMeta(page.getRecords());
        return PageResponse.of(page, responses);
    }

    @Override
    public BlogArchiveResponse getArchive(Integer authorId, Integer categoryId, Integer tagId) {
        LambdaQueryWrapper<BlogInfo> wrapper = new LambdaQueryWrapper<BlogInfo>()
                .select(BlogInfo.class, info -> !"content".equals(info.getColumn()))
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED);

        if (authorId != null) {
            wrapper.eq(BlogInfo::getUserId, authorId);
        }
        if (categoryId != null) {
            wrapper.eq(BlogInfo::getCategoryId, categoryId);
        }
        if (tagId != null) {
            List<Integer> taggedBlogIds = tagService.listBlogIdsByTagId(tagId);
            if (taggedBlogIds.isEmpty()) {
                return emptyArchive();
            }
            wrapper.in(BlogInfo::getId, taggedBlogIds);
        }

        wrapper.orderByDesc(BlogInfo::getCreateTime).orderByDesc(BlogInfo::getId);
        List<BlogInfo> blogs = blogMapper.selectList(wrapper);
        if (blogs.isEmpty()) {
            return emptyArchive();
        }

        List<BlogInfoResponse> enriched = toResponseWithMeta(blogs);

        long totalViews = 0L;
        Set<Integer> categoryIdSet = new HashSet<>();
        Set<Integer> tagIdSet = new HashSet<>();

        // 按年 -> 月保序分组（因源列表已按时间倒序，分组自然保持年月倒序）
        Map<Integer, Map<Integer, List<BlogArchiveResponse.ArchiveBlogItem>>> grouped = new LinkedHashMap<>();

        for (BlogInfoResponse blog : enriched) {
            int views = blog.getViewCount() == null ? 0 : blog.getViewCount();
            totalViews += views;
            if (blog.getCategoryId() != null) {
                categoryIdSet.add(blog.getCategoryId());
            }
            if (blog.getTags() != null) {
                for (TagResponse t : blog.getTags()) {
                    if (t.getId() != null) {
                        tagIdSet.add(t.getId());
                    }
                }
            }

            LocalDateTime time = blog.getCreateTime() != null
                    ? blog.getCreateTime()
                    : (blog.getUpdateTime() != null ? blog.getUpdateTime() : LocalDateTime.now());
            int year = time.getYear();
            int month = time.getMonthValue();

            BlogArchiveResponse.ArchiveBlogItem item = new BlogArchiveResponse.ArchiveBlogItem();
            item.setId(blog.getId());
            item.setTitle(blog.getTitle());
            item.setSummary(blog.getSummary());
            item.setUserId(blog.getUserId());
            item.setAuthorName(blog.getAuthorName());
            item.setCategoryId(blog.getCategoryId());
            item.setCategoryName(blog.getCategoryName());
            item.setViewCount(views);
            item.setWordCount(blog.getWordCount());
            item.setTags(blog.getTags());
            item.setCreateTime(time);

            grouped.computeIfAbsent(year, k -> new LinkedHashMap<>())
                    .computeIfAbsent(month, k -> new ArrayList<>())
                    .add(item);
        }

        List<BlogArchiveResponse.ArchiveYearGroup> yearGroups = new ArrayList<>();
        for (Map.Entry<Integer, Map<Integer, List<BlogArchiveResponse.ArchiveBlogItem>>> yEntry : grouped.entrySet()) {
            BlogArchiveResponse.ArchiveYearGroup yearGroup = new BlogArchiveResponse.ArchiveYearGroup();
            yearGroup.setYear(yEntry.getKey());

            List<BlogArchiveResponse.ArchiveMonthGroup> monthGroups = new ArrayList<>();
            int yearCount = 0;
            for (Map.Entry<Integer, List<BlogArchiveResponse.ArchiveBlogItem>> mEntry : yEntry.getValue().entrySet()) {
                BlogArchiveResponse.ArchiveMonthGroup monthGroup = new BlogArchiveResponse.ArchiveMonthGroup();
                monthGroup.setMonth(mEntry.getKey());
                monthGroup.setItems(mEntry.getValue());
                monthGroup.setCount(mEntry.getValue().size());
                yearCount += mEntry.getValue().size();
                monthGroups.add(monthGroup);
            }
            yearGroup.setCount(yearCount);
            yearGroup.setMonths(monthGroups);
            yearGroups.add(yearGroup);
        }

        BlogArchiveResponse archive = new BlogArchiveResponse();
        archive.setTotalBlogs((long) enriched.size());
        archive.setTotalViews(totalViews);
        archive.setTotalCategories(categoryIdSet.size());
        archive.setTotalTags(tagIdSet.size());
        archive.setYears(yearGroups);
        return archive;
    }

    /**
     * 更新博客（校验当前登录用户是否为文章作者后更新内容、摘要、分类与标签）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean update(UpBlogParam upBlogParam) {
        BlogInfo existing = checkBlogOwner(upBlogParam.getId());
        if (upBlogParam.getCategoryId() != null) {
            categoryService.validateCategoryExists(upBlogParam.getCategoryId());
        }

        String nextTitle = StringUtils.hasText(upBlogParam.getTitle())
                ? upBlogParam.getTitle().trim()
                : existing.getTitle();
        String nextContent = upBlogParam.getContent() != null
                ? upBlogParam.getContent()
                : existing.getContent();
        boolean updateMeta = Boolean.TRUE.equals(upBlogParam.getUpdateMeta());

        String nextSummary;
        if (updateMeta || upBlogParam.getSummary() != null) {
            nextSummary = MarkdownUtils.buildSummary(upBlogParam.getSummary(), nextContent);
        } else if (!StringUtils.hasText(existing.getSummary())) {
            nextSummary = MarkdownUtils.buildSummary(null, nextContent);
        } else {
            nextSummary = existing.getSummary();
        }

        int nextWordCount = MarkdownUtils.countWords(nextContent);

        LambdaUpdateWrapper<BlogInfo> updateWrapper = new LambdaUpdateWrapper<BlogInfo>()
                .eq(BlogInfo::getId, existing.getId())
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED)
                .set(BlogInfo::getTitle, nextTitle)
                .set(BlogInfo::getContent, nextContent)
                .set(BlogInfo::getSummary, nextSummary)
                .set(BlogInfo::getWordCount, nextWordCount)
                .set(BlogInfo::getUpdateTime, LocalDateTime.now().withNano(0));

        if (updateMeta) {
            updateWrapper.set(BlogInfo::getCategoryId, upBlogParam.getCategoryId());
        } else if (upBlogParam.getCategoryId() != null) {
            updateWrapper.set(BlogInfo::getCategoryId, upBlogParam.getCategoryId());
        }

        int rows = blogMapper.update(null, updateWrapper);
        if (upBlogParam.getTags() != null) {
            tagService.syncBlogTags(existing.getId(), upBlogParam.getTags());
        }
        return rows > 0;
    }

    /**
     * 删除博客（校验当前登录用户是否为文章作者后，调用 deleteById 触发 @TableLogic 逻辑删除）
     */
    @Override
    public Boolean delete(Integer blogId) {
        checkBlogOwner(blogId);
        try {
            int result = blogMapper.deleteById(blogId);
            return result > 0;
        } catch (Exception e) {
            log.error("删除博客失败, blogId={}", blogId, e);
            return false;
        }
    }

    /**
     * 批量回填作者、分类、标签，彻底消除列表与归档的 N+1 查询
     */
    private List<BlogInfoResponse> toResponseWithMeta(List<BlogInfo> blogInfos) {
        if (blogInfos == null || blogInfos.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Integer> userIds = blogInfos.stream()
                .map(BlogInfo::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Integer> categoryIds = blogInfos.stream()
                .map(BlogInfo::getCategoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Integer> blogIds = blogInfos.stream()
                .map(BlogInfo::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Integer, UserInfo> authorMap = userIds.isEmpty()
                ? Collections.emptyMap()
                : userMapper.selectList(
                                new LambdaQueryWrapper<UserInfo>()
                                        .eq(UserInfo::getDeleteFlag, Constant.UNDELETED)
                                        .in(UserInfo::getId, userIds))
                        .stream()
                        .collect(Collectors.toMap(UserInfo::getId, Function.identity(), (a, b) -> a));

        Map<Integer, CategoryInfo> categoryMap = categoryService.getCategoryMapByIds(categoryIds);
        Map<Integer, List<TagResponse>> tagsMap = tagService.getTagsByBlogIds(blogIds);

        return blogInfos.stream().map(blogInfo -> {
            BlogInfoResponse response = BeanTransfer.trans(blogInfo);
            response.setViewCount(blogInfo.getViewCount() == null ? 0 : blogInfo.getViewCount());
            response.setWordCount(blogInfo.getWordCount() == null ? 0 : blogInfo.getWordCount());

            UserInfo author = authorMap.get(blogInfo.getUserId());
            if (author != null) {
                String displayName = StringUtils.hasText(author.getNickname())
                        ? author.getNickname().trim()
                        : author.getUserName();
                response.setAuthorName(displayName);
                response.setAuthorGithubUrl(author.getGithubUrl());
            }

            CategoryInfo category = categoryMap.get(blogInfo.getCategoryId());
            if (category != null) {
                response.setCategoryName(category.getName());
            }

            response.setTags(tagsMap.getOrDefault(blogInfo.getId(), Collections.emptyList()));
            return response;
        }).collect(Collectors.toList());
    }

    /**
     * 上一篇（发布时间更新的相邻一篇）
     */
    private BlogNavItem findPrevBlog(BlogInfo current) {
        LambdaQueryWrapper<BlogInfo> wrapper = new LambdaQueryWrapper<BlogInfo>()
                .select(BlogInfo::getId, BlogInfo::getTitle)
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED);

        if (current.getCreateTime() != null) {
            wrapper.and(w -> w.gt(BlogInfo::getCreateTime, current.getCreateTime())
                    .or(eq -> eq.eq(BlogInfo::getCreateTime, current.getCreateTime())
                            .gt(BlogInfo::getId, current.getId())));
            wrapper.orderByAsc(BlogInfo::getCreateTime).orderByAsc(BlogInfo::getId);
        } else {
            wrapper.gt(BlogInfo::getId, current.getId()).orderByAsc(BlogInfo::getId);
        }
        wrapper.last("LIMIT 1");

        BlogInfo prev = blogMapper.selectOne(wrapper);
        return prev == null ? null : new BlogNavItem(prev.getId(), prev.getTitle());
    }

    /**
     * 下一篇（发布时间更早的相邻一篇）
     */
    private BlogNavItem findNextBlog(BlogInfo current) {
        LambdaQueryWrapper<BlogInfo> wrapper = new LambdaQueryWrapper<BlogInfo>()
                .select(BlogInfo::getId, BlogInfo::getTitle)
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED);

        if (current.getCreateTime() != null) {
            wrapper.and(w -> w.lt(BlogInfo::getCreateTime, current.getCreateTime())
                    .or(eq -> eq.eq(BlogInfo::getCreateTime, current.getCreateTime())
                            .lt(BlogInfo::getId, current.getId())));
            wrapper.orderByDesc(BlogInfo::getCreateTime).orderByDesc(BlogInfo::getId);
        } else {
            wrapper.lt(BlogInfo::getId, current.getId()).orderByDesc(BlogInfo::getId);
        }
        wrapper.last("LIMIT 1");

        BlogInfo next = blogMapper.selectOne(wrapper);
        return next == null ? null : new BlogNavItem(next.getId(), next.getTitle());
    }

    private void applyTimeFilter(LambdaQueryWrapper<BlogInfo> wrapper, Integer year, Integer month) {
        if (year == null || year < 1970 || year > 2100) {
            return;
        }
        LocalDateTime start;
        LocalDateTime end;
        if (month != null && month >= 1 && month <= 12) {
            start = LocalDateTime.of(year, month, 1, 0, 0);
            end = start.plusMonths(1);
        } else {
            start = LocalDateTime.of(year, 1, 1, 0, 0);
            end = start.plusYears(1);
        }
        wrapper.ge(BlogInfo::getCreateTime, start).lt(BlogInfo::getCreateTime, end);
    }

    private void applySort(LambdaQueryWrapper<BlogInfo> wrapper, String sort) {
        String normalized = sort == null ? "latest" : sort.trim().toLowerCase(Locale.ROOT);
        switch (normalized) {
            case "views" -> wrapper.orderByDesc(BlogInfo::getViewCount).orderByDesc(BlogInfo::getId);
            case "updated" -> wrapper.orderByDesc(BlogInfo::getUpdateTime).orderByDesc(BlogInfo::getId);
            default -> wrapper.orderByDesc(BlogInfo::getCreateTime).orderByDesc(BlogInfo::getId);
        }
    }

    private PageResponse<BlogInfoResponse> emptyPage(int pageNum, int pageSize) {
        PageResponse<BlogInfoResponse> response = new PageResponse<>();
        response.setPageNum(pageNum);
        response.setPageSize(pageSize);
        response.setTotal(0L);
        response.setPages(0L);
        response.setHasPrev(false);
        response.setHasNext(false);
        response.setRecords(Collections.emptyList());
        return response;
    }

    private BlogArchiveResponse emptyArchive() {
        BlogArchiveResponse archive = new BlogArchiveResponse();
        archive.setTotalBlogs(0L);
        archive.setTotalViews(0L);
        archive.setTotalCategories(0);
        archive.setTotalTags(0);
        archive.setYears(Collections.emptyList());
        return archive;
    }

    /**
     * 校验博客存在且当前登录用户为作者
     */
    private BlogInfo checkBlogOwner(Integer blogId) {
        Integer currentUserId = UserContext.require();
        BlogInfo existing = blogMapper.selectById(blogId);
        if (existing == null) {
            throw new BlogException("博客不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUserId)) {
            throw new BlogException("无权操作他人的博客");
        }
        return existing;
    }

    public Integer updateBlog(BlogInfo blogInfo) {
        return blogMapper.updateById(blogInfo);
    }
}
