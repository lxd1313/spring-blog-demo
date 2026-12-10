package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.utils.BeanTransfer;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.request.BlogAddRequest;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.service.BlogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 博客业务服务实现类
 *
 * <p>通过 {@code @Service("blogService")} 将当前实现类注册为 Spring 容器中的 Bean，
 * Bean 名称显式指定为 "blogService"，供 Controller 层注入调用。</p>
 */
@Service("blogService")
public class BlogServiceImpl implements BlogService {

    /**
     * 博客数据访问层 Mapper，由 Spring 自动按类型注入 MyBatis-Plus 代理对象
     */
    @Autowired
    private BlogMapper blogMapper;

    @Override
    public BlogInfoResponse getBlogDetail(Integer blogId) {
        BlogInfo blogInfo = blogMapper.selectOne(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getId, blogId).eq(BlogInfo::getDeleteFlag, Constant.UNDELETED));
        return BeanTransfer.trans(blogInfo);
    }

    @Override
    public Integer addBlog(BlogAddRequest blogAddRequest) {
        BlogInfo blogInfo = new BlogInfo();
        blogInfo.setTitle(blogAddRequest.getTitle());
        blogInfo.setContent(blogAddRequest.getContent());
        blogMapper.insert(blogInfo);
        return blogInfo.getId();
    }

    /**
     * 查询所有未删除的博客列表，并按主键倒序排列（最新发布的在前）
     *
     * @return 转换后的博客响应对象列表 {@link BlogInfoResponse}
     */
    @Override
    public List<BlogInfoResponse> getList() {
        // 1. 构造 LambdaQueryWrapper 条件查询器，查询未逻辑删除的博客记录并按 id 降序排列
        // 使用方法引用（BlogInfo::getDeleteFlag 等）可在编译期校验字段名，避免硬编码列名出错
        List<BlogInfo> blogInfos = blogMapper.selectList(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED)
                .orderByDesc(BlogInfo::getId));

        // 2. 使用 Java Stream 将数据库实体对象（DO）逐个转换为接口响应对象（VO/Response）
        List<BlogInfoResponse> blogInfoResponses = blogInfos.stream()
                .map(blogInfo -> BeanTransfer.trans(blogInfo))
                .collect(Collectors.toList());

        // 3. 返回封装好的响应列表
        return blogInfoResponses;
    }
}