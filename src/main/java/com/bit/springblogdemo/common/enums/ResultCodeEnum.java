package com.bit.springblogdemo.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum ResultCodeEnum {
    SUCCESS(200),
    FAIL(-1)
    ;

    private final int code;
}