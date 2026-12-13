package com.bit.springblogdemo.common.utils;

import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.AddBlogRequest;
import com.bit.springblogdemo.pojo.request.UpBlogParam;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import org.springframework.beans.BeanUtils;

import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;

public class BeanTransfer {
    public static BlogInfoResponse trans(BlogInfo blogInfo) {
        BlogInfoResponse blogInfoResponse = new BlogInfoResponse();
        BeanUtils.copyProperties(blogInfo, blogInfoResponse);

        return blogInfoResponse;

    }

    public static UserInfoResponse trans(UserInfo userInfo) {
        UserInfoResponse userInfoResponse = new UserInfoResponse();
        BeanUtils.copyProperties(userInfo, userInfoResponse);

        return userInfoResponse;
    }

    public static BlogInfo trans(AddBlogRequest addBlogRequest) {
        BlogInfo blogInfo = new BlogInfo();
        BeanUtils.copyProperties(addBlogRequest, blogInfo);

        return blogInfo;
    }

    public static BlogInfo trans(UpBlogParam upBlogParam) {
        BlogInfo blogInfo = new BlogInfo();
        BeanUtils.copyProperties(upBlogParam, blogInfo);
        return blogInfo;
    }
}