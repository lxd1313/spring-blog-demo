package com.bit.springblogdemo.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.LoginUser;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.mapper.CommentMapper;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.dataobject.CommentInfo;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.BlogAddRequest;
import com.bit.springblogdemo.pojo.request.BlogUpdateRequest;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.service.impl.BlogServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 博客业务服务单元测试（基于 JUnit 5 + Mockito，不依赖外部 MySQL）
 *
 * <p>覆盖博客列表批量组装（防 N+1 查询）、Markdown 摘要清洗截断、详情 404 校验、
 * 本人发布/编辑/逻辑删除成功、越权编辑/删除抛 403 以及 JSON 序列化契约验证。</p>
 */
@ExtendWith(MockitoExtension.class)
class BlogServiceTest {

    /** 模拟博客 Mapper */
    @Mock
    private BlogMapper blogMapper;

    /** 模拟用户 Mapper */
    @Mock
    private UserMapper userMapper;

    /** 模拟评论 Mapper */
    @Mock
    private CommentMapper commentMapper;

    /** 被测博客服务实现类 */
    @InjectMocks
    private BlogServiceImpl blogService;

    /**
     * 按需初始化 MyBatis-Plus 实体元数据缓存，确保纯 Mockito 环境下 LambdaQueryWrapper 正常解析字段，
     * 同时避免覆盖 Spring 集成测试已注册的 TableInfo 缓存
     */
    @BeforeAll
    static void initMyBatisPlusTableInfo() {
        ensureTableInfoInitialized(BlogInfo.class);
        ensureTableInfoInitialized(UserInfo.class);
        ensureTableInfoInitialized(CommentInfo.class);
    }

    /**
     * 仅在指定实体尚未注册 TableInfo 时进行轻量初始化
     *
     * @param entityClass 实体类型
     */
    private static void ensureTableInfoInitialized(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) == null) {
            MybatisConfiguration configuration = new MybatisConfiguration();
            MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
            assistant.setCurrentNamespace(entityClass.getName());
            TableInfoHelper.initTableInfo(assistant, entityClass);
        }
    }

    /**
     * 每条测试执行完毕后清理 ThreadLocal 登录上下文，防止跨用例串号
     */
    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    /**
     * 验证博客列表批量查询作者与评论数（无 N+1）、正确计算摘要与 isOwner，且 JSON 字段名锁定为 isOwner 且不含密码
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldAssembleBlogListWithBatchQueriesAndVerifyJsonContract() {
        UserContext.set(new LoginUser(1, "zhangsan"));

        // 构造一篇包含 Markdown 语法且超长正文的博客，以及一篇他人发布的短博客
        BlogInfo blog2 = new BlogInfo();
        blog2.setId(2);
        blog2.setTitle("第二篇技术笔记");
        blog2.setContent("# 一级标题\n> 引用一段话\n**加粗内容**与[链接文字](https://example.com)以及`code_block`\n"
                + "这是一段用于测试摘要截断上限的超长正文内容".repeat(10));
        blog2.setUserId(2);
        blog2.setDeleteFlag(Constant.UNDELETED);
        blog2.setCreateTime(LocalDateTime.of(2026, 12, 9, 10, 0, 0));
        blog2.setUpdateTime(LocalDateTime.of(2026, 12, 9, 10, 30, 0));

        BlogInfo blog1 = new BlogInfo();
        blog1.setId(1);
        blog1.setTitle("第一篇博客");
        blog1.setContent("## 简介\nHello **Spring Blog**");
        blog1.setUserId(1);
        blog1.setDeleteFlag(Constant.UNDELETED);
        blog1.setCreateTime(LocalDateTime.of(2026, 12, 8, 9, 0, 0));
        blog1.setUpdateTime(LocalDateTime.of(2026, 12, 8, 9, 15, 0));

        UserInfo user1 = new UserInfo();
        user1.setId(1);
        user1.setUserName("zhangsan");
        user1.setPassword("secret-pwd-1");
        user1.setGithubUrl("https://github.com/zhangsan");

        UserInfo user2 = new UserInfo();
        user2.setId(2);
        user2.setUserName("lisi");
        user2.setPassword("secret-pwd-2");
        user2.setGithubUrl("https://github.com/lisi");

        when(blogMapper.selectList(any(Wrapper.class))).thenReturn(List.of(blog2, blog1));
        when(userMapper.selectByIds(any(Collection.class))).thenReturn(List.of(user1, user2));
        when(commentMapper.countByBlogIds(any(Collection.class))).thenReturn(List.of(
                Map.of("blogId", 1, "commentCount", 3L)
        ));

        List<BlogInfoResponse> result = blogService.getList();

        // 1. 断言列表条目与批量关联字段正确
        assertEquals(2, result.size());

        BlogInfoResponse first = result.get(0);
        assertEquals(2, first.getId());
        assertEquals("lisi", first.getAuthorName());
        assertEquals("https://github.com/lisi", first.getAuthorGithubUrl());
        assertEquals(0L, first.getCommentCount());
        assertFalse(first.getIsOwner());
        assertNotNull(first.getSummary());
        assertTrue(first.getSummary().length() <= Constant.BLOG_SUMMARY_MAX_LENGTH);
        assertFalse(first.getSummary().contains("#"));
        assertFalse(first.getSummary().contains("**"));
        assertFalse(first.getSummary().contains("https://example.com"));

        BlogInfoResponse second = result.get(1);
        assertEquals(1, second.getId());
        assertEquals("zhangsan", second.getAuthorName());
        assertEquals("https://github.com/zhangsan", second.getAuthorGithubUrl());
        assertEquals(3L, second.getCommentCount());
        assertTrue(second.getIsOwner());
        assertEquals("简介 Hello Spring Blog", second.getSummary());

        // 2. 断言作者与评论数均仅执行 1 次批量查询，无 N+1 查询
        verify(userMapper, times(1)).selectByIds(any(Collection.class));
        verify(commentMapper, times(1)).countByBlogIds(any(Collection.class));
        verify(userMapper, never()).selectById(any(Serializable.class));

        // 3. 断言 Jackson 3 序列化结果锁定为 isOwner，且严禁泄露 password 字段
        ObjectMapper objectMapper = new ObjectMapper();
        String json = objectMapper.writeValueAsString(second);
        assertTrue(json.contains("\"isOwner\":true"));
        assertFalse(json.contains("\"owner\":"));
        assertFalse(json.contains("password"));
        assertFalse(json.contains("secret-pwd"));
    }

    /**
     * 验证无博客数据时直接返回空集合，且不触发无意义的批量子查询
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyListWhenNoBlogsExist() {
        when(blogMapper.selectList(any(Wrapper.class))).thenReturn(Collections.emptyList());

        List<BlogInfoResponse> result = blogService.getList();

        assertTrue(result.isEmpty());
        verify(userMapper, never()).selectByIds(any(Collection.class));
        verify(commentMapper, never()).countByBlogIds(any(Collection.class));
    }

    /**
     * 验证查询存在的博客详情时正确补齐作者脱敏信息、评论数与归属标记
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnBlogDetailWithAuthorAndCommentCount() {
        UserContext.set(new LoginUser(1, "zhangsan"));

        BlogInfo blog = new BlogInfo();
        blog.setId(10);
        blog.setTitle("详情标题");
        blog.setContent("详情正文");
        blog.setUserId(1);
        blog.setDeleteFlag(Constant.UNDELETED);

        UserInfo author = new UserInfo();
        author.setId(1);
        author.setUserName("zhangsan");
        author.setPassword("secret");
        author.setGithubUrl("https://github.com/zhangsan");

        when(blogMapper.selectOne(any(Wrapper.class))).thenReturn(blog);
        when(userMapper.selectById(1)).thenReturn(author);
        when(commentMapper.selectCount(any(Wrapper.class))).thenReturn(5L);

        BlogInfoResponse detail = blogService.getBlogDetail(10);

        assertEquals(10, detail.getId());
        assertEquals("zhangsan", detail.getAuthorName());
        assertEquals("https://github.com/zhangsan", detail.getAuthorGithubUrl());
        assertEquals(5L, detail.getCommentCount());
        assertTrue(detail.getIsOwner());
    }

    /**
     * 验证查询不存在或已逻辑删除的博客详情时抛出 404 业务异常，避免空指针
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldThrowNotFoundWhenBlogDetailDoesNotExist() {
        when(blogMapper.selectOne(any(Wrapper.class))).thenReturn(null);

        BlogException exception = assertThrows(BlogException.class, () -> blogService.getBlogDetail(999));

        assertEquals(ResultCodeEnum.NOT_FOUND.getCode(), exception.getCode());
        assertEquals("博客不存在或已删除", exception.getMessage());
    }

    /**
     * 验证本人新增博客时强制绑定当前登录用户 ID 并返回自增主键
     */
    @Test
    void shouldAddBlogBindingCurrentUserId() {
        UserContext.set(new LoginUser(1, "zhangsan"));

        BlogAddRequest request = new BlogAddRequest();
        request.setTitle("  新博客标题  ");
        request.setContent("新博客正文");

        when(blogMapper.insert(any(BlogInfo.class))).thenAnswer(invocation -> {
            BlogInfo entity = invocation.getArgument(0);
            entity.setId(101);
            return 1;
        });

        Integer blogId = blogService.addBlog(request);

        assertEquals(101, blogId);
        ArgumentCaptor<BlogInfo> captor = ArgumentCaptor.forClass(BlogInfo.class);
        verify(blogMapper, times(1)).insert(captor.capture());
        assertEquals(1, captor.getValue().getUserId());
        assertEquals("新博客标题", captor.getValue().getTitle());
        assertEquals("新博客正文", captor.getValue().getContent());
        assertEquals(Constant.UNDELETED, captor.getValue().getDeleteFlag());
    }

    /**
     * 验证本人编辑自己的博客成功更新标题与正文
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldUpdateOwnBlogSuccessfully() {
        UserContext.set(new LoginUser(1, "zhangsan"));

        BlogInfo existing = new BlogInfo();
        existing.setId(10);
        existing.setUserId(1);
        existing.setTitle("旧标题");
        existing.setContent("旧内容");
        existing.setDeleteFlag(Constant.UNDELETED);

        BlogUpdateRequest request = new BlogUpdateRequest();
        request.setId(10);
        request.setTitle("更新后的标题");
        request.setContent("更新后的正文");

        when(blogMapper.selectOne(any(Wrapper.class))).thenReturn(existing);
        when(blogMapper.updateById(any(BlogInfo.class))).thenReturn(1);

        Boolean updated = blogService.updateBlog(request);

        assertTrue(updated);
        ArgumentCaptor<BlogInfo> captor = ArgumentCaptor.forClass(BlogInfo.class);
        verify(blogMapper, times(1)).updateById(captor.capture());
        assertEquals(10, captor.getValue().getId());
        assertEquals("更新后的标题", captor.getValue().getTitle());
        assertEquals("更新后的正文", captor.getValue().getContent());
    }

    /**
     * 验证越权编辑他人博客时抛出 403 异常，且不执行任何数据库更新
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldThrowForbiddenWhenUpdatingOthersBlog() {
        UserContext.set(new LoginUser(2, "lisi"));

        BlogInfo existing = new BlogInfo();
        existing.setId(10);
        existing.setUserId(1);
        existing.setDeleteFlag(Constant.UNDELETED);

        BlogUpdateRequest request = new BlogUpdateRequest();
        request.setId(10);
        request.setTitle("恶意篡改标题");
        request.setContent("恶意篡改内容");

        when(blogMapper.selectOne(any(Wrapper.class))).thenReturn(existing);

        BlogException exception = assertThrows(BlogException.class, () -> blogService.updateBlog(request));

        assertEquals(ResultCodeEnum.FORBIDDEN.getCode(), exception.getCode());
        assertEquals("无权修改他人博客", exception.getMessage());
        verify(blogMapper, never()).updateById(any(BlogInfo.class));
    }

    /**
     * 验证本人逻辑删除自己的博客成功
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldDeleteOwnBlogSuccessfully() {
        UserContext.set(new LoginUser(1, "zhangsan"));

        BlogInfo existing = new BlogInfo();
        existing.setId(10);
        existing.setUserId(1);
        existing.setDeleteFlag(Constant.UNDELETED);

        when(blogMapper.selectOne(any(Wrapper.class))).thenReturn(existing);
        when(blogMapper.deleteById(10)).thenReturn(1);

        Boolean deleted = blogService.deleteBlog(10);

        assertTrue(deleted);
        verify(blogMapper, times(1)).deleteById(10);
    }

    /**
     * 验证越权删除他人博客时抛出 403 异常，且不执行删除操作
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldThrowForbiddenWhenDeletingOthersBlog() {
        UserContext.set(new LoginUser(2, "lisi"));

        BlogInfo existing = new BlogInfo();
        existing.setId(10);
        existing.setUserId(1);
        existing.setDeleteFlag(Constant.UNDELETED);

        when(blogMapper.selectOne(any(Wrapper.class))).thenReturn(existing);

        BlogException exception = assertThrows(BlogException.class, () -> blogService.deleteBlog(10));

        assertEquals(ResultCodeEnum.FORBIDDEN.getCode(), exception.getCode());
        assertEquals("无权删除他人博客", exception.getMessage());
        verify(blogMapper, never()).deleteById(any(Serializable.class));
    }

    /**
     * 验证删除不存在的博客时抛出 404 异常
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldThrowNotFoundWhenDeletingNonExistentBlog() {
        UserContext.set(new LoginUser(1, "zhangsan"));
        when(blogMapper.selectOne(any(Wrapper.class))).thenReturn(null);

        BlogException exception = assertThrows(BlogException.class, () -> blogService.deleteBlog(404));

        assertEquals(ResultCodeEnum.NOT_FOUND.getCode(), exception.getCode());
        assertEquals("博客不存在或已删除", exception.getMessage());
        verify(blogMapper, never()).deleteById(any(Serializable.class));
    }
}
