package com.smartmeeting.service;

/** 业务异常：用于向界面层传递可读的校验/业务错误信息。 */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}