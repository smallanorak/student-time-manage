package com.studenttimemanage.account.service;

/** 微信小程序 code2session：用登录 code 换 openid。 */
public interface WechatSessionClient {

    /** 凭小程序登录 code 换取 openid；凭据缺失或上游失败时抛业务异常。 */
    String resolveOpenid(String code);
}
