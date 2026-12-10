package com.bit.springblogdemo.common.exception;

import lombok.Data;

@Data
public class BlogException extends RuntimeException{

    private Integer code;
    private String message;

    public BlogException(String message, String message1, Integer code) {
        super(message);
        this.message = message1;
        this.code = code;
    }

    public BlogException(String message) {
        this.message = message;
    }
}