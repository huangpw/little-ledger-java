package com.hpwtop.modules.user.controller.app;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.EntityUtils;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.base.entity.sys.BaseSysUserEntity;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.user.entity.UserInfoEntity;
import com.hpwtop.modules.user.service.UserInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;

@RequiredArgsConstructor
@Tag(name = "用户信息", description = "用户信息")
@HpwtopRestController
public class AppUserInfoController {

    private final UserInfoService userInfoService;
    private final BaseSysUserMapper baseSysUserMapper;

    @Operation(summary = "用户个人信息", description = "获得App、小程序或者其他应用的用户个人信息")
    @GetMapping("/person")
    public R person() {
        Long userId = HpwtopSecurityUtil.getCurrentUserId();
        BaseSysUserEntity sysUser = baseSysUserMapper.selectOneById(userId);
        if (sysUser != null) {
            return R.ok(Dict.create()
                .set("id", sysUser.getId())
                .set("username", sysUser.getUsername())
                .set("nickName", StrUtil.blankToDefault(sysUser.getNickName(), sysUser.getName()))
                .set("phone", sysUser.getPhone())
                .set("email", sysUser.getEmail())
                .set("avatarUrl", sysUser.getHeadImg())
                .set("headImg", sysUser.getHeadImg())
                .set("status", sysUser.getStatus()));
        }
        UserInfoEntity userInfoEntity = userInfoService.person(userId);
        return R.ok(userInfoEntity == null ? null : EntityUtils.toMap(userInfoEntity, "password"));
    }

    @Operation(summary = "更新用户信息")
    @PostMapping("/updatePerson")
    public R updatePerson(@RequestAttribute JSONObject requestParams) {
        Long userId = HpwtopSecurityUtil.getCurrentUserId();
        BaseSysUserEntity sysUser = baseSysUserMapper.selectOneById(userId);
        if (sysUser != null) {
            BaseSysUserEntity update = new BaseSysUserEntity();
            update.setId(userId);
            String nickName = requestParams.getStr("nickName");
            if (StrUtil.isNotBlank(nickName)) {
                update.setNickName(nickName);
                update.setName(nickName);
            }
            String avatarUrl = StrUtil.blankToDefault(requestParams.getStr("avatarUrl"), requestParams.getStr("headImg"));
            if (StrUtil.isNotBlank(avatarUrl)) {
                update.setHeadImg(avatarUrl);
            }
            String email = requestParams.getStr("email");
            if (email != null) {
                update.setEmail(email);
            }
            return R.ok(baseSysUserMapper.update(update) > 0);
        }
        UserInfoEntity infoEntity = requestParams.toBean(UserInfoEntity.class);
        infoEntity.setId(userId);
        return R.ok(
            userInfoService.updateById(infoEntity)
        );
    }

    @Operation(summary = "更新用户密码")
    @PostMapping("/updatePassword")
    public R updatePassword(
        @RequestAttribute JSONObject requestParams
    ) {
        String password = requestParams.get("password", String.class);
        String code = requestParams.get("code", String.class);
        userInfoService.updatePassword(HpwtopSecurityUtil.getCurrentUserId(), password, code);
        return R.ok();
    }

    @Operation(summary = "注销")
    @PostMapping("/logoff")
    public R logoff() {
        userInfoService.logoff(HpwtopSecurityUtil.getCurrentUserId());
        return R.ok();
    }

    @Operation(summary = "绑定手机号")
    @PostMapping("/bindPhone")
    public R bindPhone(
        @RequestAttribute JSONObject requestParams) {
        String phone = requestParams.get("phone", String.class);
        String code = requestParams.get("code", String.class);
        userInfoService.bindPhone(HpwtopSecurityUtil.getCurrentUserId(), phone, code);
        return R.ok();
    }
}
