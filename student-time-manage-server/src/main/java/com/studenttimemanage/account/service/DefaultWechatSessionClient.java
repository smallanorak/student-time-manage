package com.studenttimemanage.account.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * 微信 code2session 真实调用。凭据走环境变量；未配置或上游返回错误码时返回认证失败，不静默降级。
 */
@Component
public class DefaultWechatSessionClient implements WechatSessionClient {

    private static final Logger log = LoggerFactory.getLogger(DefaultWechatSessionClient.class);
    private static final String JCODE_URL = "https://api.weixin.qq.com/sns/jscode2session";

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper;
    private final String appid;
    private final String secret;

    public DefaultWechatSessionClient(ObjectMapper objectMapper,
                                      @Value("${smtm.wechat.appid:}") String appid,
                                      @Value("${smtm.wechat.secret:}") String secret) {
        this.objectMapper = objectMapper;
        this.appid = appid;
        this.secret = secret;
    }

    @Override
    @SuppressWarnings("unchecked")
    public String resolveOpenid(String code) {
        if (appid.isBlank() || secret.isBlank()) {
            throw new BizException(ErrorCode.AUTH_FAILED, "微信登录未配置");
        }
        if (code == null || code.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "登录 code 不能为空");
        }
        try {
            String url = JCODE_URL + "?appid=" + appid + "&secret=" + secret
                    + "&js_code=" + code + "&grant_type=authorization_code";
            ResponseEntity<String> resp = restTemplate.getForEntity(url, String.class);
            Map<String, Object> body = objectMapper.readValue(resp.getBody(), Map.class);
            Object errcode = body.get("errcode");
            if (errcode != null && !"0".equals(String.valueOf(errcode)) && !Integer.valueOf(0).equals(errcode)) {
                log.warn("微信 code2session 返回错误: {}", body.get("errmsg"));
                throw new BizException(ErrorCode.AUTH_FAILED);
            }
            Object openid = body.get("openid");
            if (openid == null) {
                throw new BizException(ErrorCode.AUTH_FAILED);
            }
            return String.valueOf(openid);
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("微信 code2session 调用失败", ex);
            throw new BizException(ErrorCode.SYSTEM_ERROR);
        }
    }
}
