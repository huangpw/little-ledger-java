package com.hpwtop.core.notify.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.hpwtop.core.config.SmsProperties;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.notify.SmsNotifyService;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 基于 Spug 推送助手（push.spug.cc）的短信验证码发送实现。
 * 兼容 /sms/<TEMPLATE_CODE>（GET ?to=&code=）与 /send/<TEMPLATE_CODE>（POST JSON）两种调用地址。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SpugSmsNotifyServiceImpl implements SmsNotifyService {

    private final SmsProperties smsProperties;

    @Override
    public String sendVerificationCode(String phone, String code, int expireMinutes) {
        if (!smsProperties.isEnabled()) {
            log.info("[SMS-MOCK] 短信通道未开启，跳过真实发送 phone={} code={} expireMinutes={}", phone, code, expireMinutes);
            return "MOCK";
        }

        SmsProperties.SpugConfig spug = smsProperties.getSpug();
        String url = spug == null || spug.getUrl() == null ? "" : spug.getUrl().trim();
        if (StrUtil.isBlank(url)) {
            throw new HpwtopException("短信服务未配置 Spug 调用地址（hpwtop.sms.spug.url）", 500);
        }

        int timeout = spug.getTimeoutMillis() > 0 ? spug.getTimeoutMillis() : 10000;
        boolean isSmsEndpoint = url.contains("/sms/");

        HttpRequest httpRequest;
        if (isSmsEndpoint) {
            // 按 Spug 短信验证码官方示例：GET https://push.spug.cc/sms/<TEMPLATE_CODE>?to=<手机号>&code=<验证码>
            httpRequest = HttpRequest.get(url)
                .form("to", phone)
                .form("code", code)
                .timeout(timeout);
        } else {
            // Spug 通用模板推送接口：POST https://push.spug.cc/send/<TEMPLATE_CODE>
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("name", StrUtil.blankToDefault(smsProperties.getAppName(), "拾账记"));
            payload.put("code", code);
            payload.put("targets", phone);
            httpRequest = HttpRequest.post(url)
                .header("Content-Type", "application/json; charset=UTF-8")
                .body(JSON.toJSONString(payload))
                .timeout(timeout);
        }

        try (HttpResponse response = httpRequest.execute()) {
            String respBody = response.body();
            if (!response.isOk()) {
                log.error("Spug 短信发送 HTTP 异常 status={} phone={} body={}", response.getStatus(), phone, respBody);
                throw new HpwtopException("短信服务请求失败（HTTP " + response.getStatus() + "）", 502);
            }

            JSONObject json = StrUtil.isNotBlank(respBody) ? JSON.parseObject(respBody) : new JSONObject();
            int respCode = json.getIntValue("code", -1);
            if (respCode != 200) {
                String errMsg = StrUtil.blankToDefault(json.getString("msg"), "短信通道返回失败");
                log.error("Spug 短信发送失败 phone={} url={} code={} msg={} raw={}", phone, url, respCode, errMsg, respBody);
                throw new HpwtopException("短信发送失败（code=" + respCode + "）：" + errMsg, 502);
            }

            String requestId = StrUtil.blankToDefault(json.getString("request_id"), "");
            log.info("Spug 短信验证码发送成功 phone={} requestId={}", phone, requestId);
            return requestId;
        } catch (HpwtopException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Spug 短信发送调用异常 phone={}", phone, ex);
            throw new HpwtopException("短信服务调用异常，请稍后重试", 502);
        }
    }
}
