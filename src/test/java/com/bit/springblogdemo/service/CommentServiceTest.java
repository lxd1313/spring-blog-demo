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
import com.bit.springblogdemo.pojo.request.CommentAddRequest;
import com.bit.springblogdemo.pojo.response.CommentInfoResponse;
import com.bit.springblogdemo.service.impl.CommentServiceImpl;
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
 * 评论业务服务单元测试（基于 JUnit 5 + Mockito，不依赖外部 MySQL）
 *
 * <p>覆盖有效博客发表评论成功、向不存在博客发表评论抛 404、评论列表批量关联用户名与 isOwner 判定、
 * 本人逻辑删除评论成功、越权删除他人评论抛 403 以及 JSON 序列化契约验证。</p>
 */
@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    /** 模拟评论 Mapper */
    @Mock
    private CommentMapper commentMapper;

    /** 模拟博客 Mapper */
    @Mock
    private BlogMapper blogMapper;

    /** 模拟用户 Mapper */
    @Mock
    private UserMapper userMapper;

    /** 被测评论服务实现类 */
    @InjectMocks
    private CommentServiceImpl commentService;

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
     * 每条测试执行完毕后清理 ThreadLocal 登录上下文
     */
    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    /**
     * 验证向有效博客发表评论成功，强制绑定当前用户 ID 并返回完整脱敏响应（锁定 JSON isOwner）
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldAddCommentSuccessfullyForExistingBlog() {
        UserContext.set(new LoginUser(2, "lisi"));

        BlogInfo blog = new BlogInfo();
        blog.setId(1);
        blog.setUserId(1);
        blog.setDeleteFlag(Constant.UNDELETED);

        CommentAddRequest request = new CommentAddRequest();
        request.setBlogId(1);
        request.setContent("  写得很棒，受益匪浅！  ");

        when(blogMapper.selectOne(any(Wrapper.class))).thenReturn(blog);
        when(commentMapper.insert(any(CommentInfo.class))).thenAnswer(invocation -> {
            CommentInfo entity = invocation.getArgument(0);
            entity.setId(55);
            return 1;
        });

        CommentInfoResponse response = commentService.addComment(request);

        // 1. 验证返回响应字段完整且脱敏
        assertEquals(55, response.getId());
        assertEquals(1, response.getBlogId());
        assertEquals(2, response.getUserId());
        assertEquals("lisi", response.getUserName());
        assertEquals("写得很棒，受益匪浅！", response.getContent());
        assertNotNull(response.getCreateTime());
        assertTrue(response.getIsOwner());

        // 2. 验证落库实体的 userId 强制取自当前登录态
        ArgumentCaptor<CommentInfo> captor = ArgumentCaptor.forClass(CommentInfo.class);
        verify(commentMapper, times(1)).insert(captor.capture());
        assertEquals(2, captor.getValue().getUserId());
        assertEquals(Constant.UNDELETED, captor.getValue().getDeleteFlag());

        // 3. 验证 Jackson 3 序列化结果锁定为 isOwner 且不包含 password
        ObjectMapper objectMapper = new ObjectMapper();
        String json = objectMapper.writeValueAsString(response);
        assertTrue(json.contains("\"isOwner\":true"));
        assertFalse(json.contains("\"owner\":"));
        assertFalse(json.contains("password"));
    }

    /**
     * 验证向不存在或已删除的博客发表评论时抛出 404 异常，且不执行评论入库
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldThrowNotFoundWhenAddingCommentToNonExistentBlog() {
        UserContext.set(new LoginUser(2, "lisi"));

        CommentAddRequest request = new CommentAddRequest();
        request.setBlogId(999);
        request.setContent("给不存在的博客评论");

        when(blogMapper.selectOne(any(Wrapper.class))).thenReturn(null);

        BlogException exception = assertThrows(BlogException.class, () -> commentService.addComment(request));

        assertEquals(ResultCodeEnum.NOT_FOUND.getCode(), exception.getCode());
        assertEquals("博客不存在或已删除", exception.getMessage());
        verify(commentMapper, never()).insert(any(CommentInfo.class));
    }

    /**
     * 验证评论列表按单次批量查用户组装 userName，并准确区分本人与他人评论的 isOwner 标记
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldListCommentsWithBatchUserLookupAndIsOwnerFlag() {
        UserContext.set(new LoginUser(1, "zhangsan"));

        CommentInfo comment1 = new CommentInfo();
        comment1.setId(11);
        comment1.setBlogId(1);
        comment1.setUserId(2);
        comment1.setContent("沙发！期待后续更新");
        comment1.setDeleteFlag(Constant.UNDELETED);
        comment1.setCreateTime(LocalDateTime.of(2026, 12, 9, 10, 0, 0));

        CommentInfo comment2 = new CommentInfo();
        comment2.setId(12);
        comment2.setBlogId(1);
        comment2.setUserId(1);
        comment2.setContent("感谢支持");
        comment2.setDeleteFlag(Constant.UNDELETED);
        comment2.setCreateTime(LocalDateTime.of(2026, 12, 9, 10, 5, 0));

        UserInfo user1 = new UserInfo();
        user1.setId(1);
        user1.setUserName("zhangsan");
        user1.setPassword("secret-1");

        UserInfo user2 = new UserInfo();
        user2.setId(2);
        user2.setUserName("lisi");
        user2.setPassword("secret-2");

        when(commentMapper.selectList(any(Wrapper.class))).thenReturn(List.of(comment1, comment2));
        when(userMapper.selectByIds(any(Collection.class))).thenReturn(List.of(user1, user2));

        List<CommentInfoResponse> result = commentService.listByBlogId(1);

        assertEquals(2, result.size());

        // 第一条为他人评论 -> isOwner 为 false
        assertEquals(11, result.get(0).getId());
        assertEquals("lisi", result.get(0).getUserName());
        assertFalse(result.get(0).getIsOwner());

        // 第二条为本人评论 -> isOwner 为 true
        assertEquals(12, result.get(1).getId());
        assertEquals("zhangsan", result.get(1).getUserName());
        assertTrue(result.get(1).getIsOwner());

        // 断言仅发起 1 次批量查询用户信息，无 N+1 查询
        verify(userMapper, times(1)).selectByIds(any(Collection.class));
        verify(userMapper, never()).selectById(any(Serializable.class));
    }

    /**
     * 验证目标博客暂无评论时返回空列表且不触发用户查询
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyListWhenBlogHasNoComments() {
        when(commentMapper.selectList(any(Wrapper.class))).thenReturn(Collections.emptyList());

        List<CommentInfoResponse> result = commentService.listByBlogId(1);

        assertTrue(result.isEmpty());
        verify(userMapper, never()).selectByIds(any(Collection.class));
    }

    /**
     * 验证本人删除自己的评论成功并触发逻辑删除
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldDeleteOwnCommentSuccessfully() {
        UserContext.set(new LoginUser(2, "lisi"));

        CommentInfo existing = new CommentInfo();
        existing.setId(20);
        existing.setBlogId(1);
        existing.setUserId(2);
        existing.setDeleteFlag(Constant.UNDELETED);

        when(commentMapper.selectOne(any(Wrapper.class))).thenReturn(existing);
        when(commentMapper.deleteById(20)).thenReturn(1);

        Boolean deleted = commentService.deleteComment(20);

        assertTrue(deleted);
        verify(commentMapper, times(1)).deleteById(20);
    }

    /**
     * 验证越权删除他人评论时抛出 403 异常，且不执行删除
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldThrowForbiddenWhenDeletingOthersComment() {
        UserContext.set(new LoginUser(1, "zhangsan"));

        CommentInfo existing = new CommentInfo();
        existing.setId(20);
        existing.setBlogId(1);
        existing.setUserId(2);
        existing.setDeleteFlag(Constant.UNDELETED);

        when(commentMapper.selectOne(any(Wrapper.class))).thenReturn(existing);

        BlogException exception = assertThrows(BlogException.class, () -> commentService.deleteComment(20));

        assertEquals(ResultCodeEnum.FORBIDDEN.getCode(), exception.getCode());
        assertEquals("无权删除他人评论", exception.getMessage());
        verify(commentMapper, never()).deleteById(any(Serializable.class));
    }

    /**
     * 验证删除不存在的评论时抛出 404 异常
     */
    @Test
    @SuppressWarnings("unchecked")
    void shouldThrowNotFoundWhenDeletingNonExistentComment() {
        UserContext.set(new LoginUser(1, "zhangsan"));
        when(commentMapper.selectOne(any(Wrapper.class))).thenReturn(null);

        BlogException exception = assertThrows(BlogException.class, () -> commentService.deleteComment(404));

        assertEquals(ResultCodeEnum.NOT_FOUND.getCode(), exception.getCode());
        assertEquals("评论不存在或已删除", exception.getMessage());
        verify(commentMapper, never()).deleteById(any(Serializable.class));
    }
}
