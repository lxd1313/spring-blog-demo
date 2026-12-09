package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.common.utils.BeanTransfer;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.mapper.CommentMapper;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.dataobject.CommentInfo;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.CommentAddRequest;
import com.bit.springblogdemo.pojo.response.CommentInfoResponse;
import com.bit.springblogdemo.service.CommentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 博客评论业务服务实现类
 *
 * <p>负责按博客查询未删除评论（批量关联评论人用户名避免 N+1 查询）、
 * 校验目标博客后发表评论、以及归属校验后的评论逻辑删除。</p>
 */
@Service
public class CommentServiceImpl implements CommentService {

    /** 评论数据访问层 Mapper */
    private final CommentMapper commentMapper;

    /** 博客数据访问层 Mapper（发表评论前校验目标博客是否存在且未删除） */
    private final BlogMapper blogMapper;

    /** 用户数据访问层 Mapper（批量查询评论人脱敏用户名） */
    private final UserMapper userMapper;

    /**
     * 构造方法注入全部 Mapper 依赖
     *
     * @param commentMapper 评论 Mapper
     * @param blogMapper    博客 Mapper
     * @param userMapper    用户 Mapper
     */
    @Autowired
    public CommentServiceImpl(CommentMapper commentMapper, BlogMapper blogMapper, UserMapper userMapper) {
        this.commentMapper = commentMapper;
        this.blogMapper = blogMapper;
        this.userMapper = userMapper;
    }

    /**
     * 查询指定博客下的所有未删除评论，按创建时间升序排列
     *
     * @param blogId 博客主键 ID
     * @return 评论响应对象列表（包含脱敏评论人用户名及 isOwner 标记）
     * @throws BlogException 当博客 ID 为空（400）时抛出
     */
    @Override
    public List<CommentInfoResponse> listByBlogId(Integer blogId) {
        if (blogId == null) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "博客ID不能为空");
        }
        // 1. 按 create_time 升序（同秒按 id 升序）查询未删除评论
        List<CommentInfo> comments = commentMapper.selectList(new LambdaQueryWrapper<CommentInfo>()
                .eq(CommentInfo::getBlogId, blogId)
                .eq(CommentInfo::getDeleteFlag, Constant.UNDELETED)
                .orderByAsc(CommentInfo::getCreateTime)
                .orderByAsc(CommentInfo::getId));
        if (comments == null || comments.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. 收集去重后的评论人 ID 集合，单次批量查询用户信息避免 N+1
        Set<Integer> userIds = comments.stream()
                .map(CommentInfo::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Integer, UserInfo> userMap = queryUserMap(userIds);
        Integer currentUserId = UserContext.getUserId();

        // 3. 逐条转换为脱敏响应对象并计算 isOwner 归属标记
        return comments.stream()
                .map(comment -> BeanTransfer.trans(comment, userMap.get(comment.getUserId()), currentUserId))
                .collect(Collectors.toList());
    }

    /**
     * 发表新评论并返回完整评论响应对象
     *
     * @param request 发表评论请求参数
     * @return 入库后的完整评论响应对象
     * @throws BlogException 当未登录（401）、目标博客不存在/已删除（404）或入库失败时抛出
     */
    @Override
    public CommentInfoResponse addComment(CommentAddRequest request) {
        Integer currentUserId = requireCurrentUserId();

        // 1. 校验目标博客必须存在且未逻辑删除，否则拒绝评论并抛出 404
        BlogInfo blogInfo = blogMapper.selectOne(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getId, request.getBlogId())
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED));
        if (blogInfo == null) {
            throw new BlogException(ResultCodeEnum.NOT_FOUND, "博客不存在或已删除");
        }

        // 2. 强制绑定当前登录用户 ID 与当前时间入库
        LocalDateTime now = LocalDateTime.now();
        CommentInfo commentInfo = new CommentInfo();
        commentInfo.setBlogId(request.getBlogId());
        commentInfo.setUserId(currentUserId);
        commentInfo.setContent(request.getContent().trim());
        commentInfo.setDeleteFlag(Constant.UNDELETED);
        commentInfo.setCreateTime(now);
        commentInfo.setUpdateTime(now);

        int rows = commentMapper.insert(commentInfo);
        if (rows <= 0) {
            throw new BlogException("发表评论失败，请稍后重试");
        }

        // 3. 优先使用登录上下文中的用户名组装响应，上下文缺失时回查用户表获取脱敏名称
        UserInfo author = resolveCommentAuthor(currentUserId);
        return BeanTransfer.trans(commentInfo, author, currentUserId);
    }

    /**
     * 逻辑删除本人发表的评论
     *
     * @param commentId 待删除评论主键 ID
     * @return 删除是否成功
     * @throws BlogException 当参数为空（400）、未登录（401）、评论不存在（404）或越权删除（403）时抛出
     */
    @Override
    public Boolean deleteComment(Integer commentId) {
        if (commentId == null) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "评论ID不能为空");
        }
        Integer currentUserId = requireCurrentUserId();

        // 1. 校验目标评论存在且未逻辑删除
        CommentInfo existing = commentMapper.selectOne(new LambdaQueryWrapper<CommentInfo>()
                .eq(CommentInfo::getId, commentId)
                .eq(CommentInfo::getDeleteFlag, Constant.UNDELETED));
        if (existing == null) {
            throw new BlogException(ResultCodeEnum.NOT_FOUND, "评论不存在或已删除");
        }

        // 2. 强制校验归属本人，禁止删除他人评论
        if (!currentUserId.equals(existing.getUserId())) {
            throw new BlogException(ResultCodeEnum.FORBIDDEN, "无权删除他人评论");
        }

        // 3. 调用 MyBatis-Plus 逻辑删除（由 @TableLogic 自动更新 delete_flag = 1）
        return commentMapper.deleteById(commentId) > 0;
    }

    /**
     * 获取当前登录用户 ID，若未登录则抛出 401 异常
     *
     * @return 当前登录用户主键 ID
     */
    private Integer requireCurrentUserId() {
        Integer currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            throw new BlogException(ResultCodeEnum.UNAUTHORIZED, "未登录或登录已过期");
        }
        return currentUserId;
    }

    /**
     * 批量查询用户信息并构建 userId -> UserInfo 映射表
     *
     * @param userIds 用户主键 ID 集合
     * @return 用户映射表
     */
    private Map<Integer, UserInfo> queryUserMap(Collection<Integer> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<UserInfo> users = userMapper.selectByIds(userIds);
        if (users == null || users.isEmpty()) {
            return Collections.emptyMap();
        }
        return users.stream()
                .filter(user -> user != null && user.getId() != null)
                .collect(Collectors.toMap(UserInfo::getId, Function.identity(), (first, second) -> first));
    }

    /**
     * 解析当前评论作者的脱敏用户信息（仅填充 id 与 userName，严禁携带密码）
     *
     * @param currentUserId 当前登录用户 ID
     * @return 包含脱敏用户名的 UserInfo 对象（可能为 null）
     */
    private UserInfo resolveCommentAuthor(Integer currentUserId) {
        String contextUserName = UserContext.getUserName();
        if (contextUserName != null && !contextUserName.isBlank()) {
            UserInfo author = new UserInfo();
            author.setId(currentUserId);
            author.setUserName(contextUserName);
            return author;
        }
        return userMapper.selectById(currentUserId);
    }
}
