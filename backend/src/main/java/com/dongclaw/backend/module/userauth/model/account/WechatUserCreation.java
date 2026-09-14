package com.dongclaw.backend.module.userauth.model.account;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

public record WechatUserCreation(
        String publicId,
        String openId,
        String unionId,
        String nickname,
        UserStatus status) {
}
