package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.pojo.response.TagResponse;
import com.bit.springblogdemo.service.TagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/tag")
public class TagController {

    @Autowired
    private TagService tagService;

    /**
     * 获取标签列表及关联文章数（游客可访问）
     */
    @GetMapping("/list")
    public List<TagResponse> list(@RequestParam(defaultValue = "false") Boolean onlyUsed) {
        return tagService.listTags(Boolean.TRUE.equals(onlyUsed));
    }
}
