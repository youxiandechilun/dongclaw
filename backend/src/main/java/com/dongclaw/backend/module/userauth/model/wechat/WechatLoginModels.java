package com.dongclaw.backend.module.userauth.model.wechat;

import com.dongclaw.backend.module.userauth.model.enums.WechatLoginStatus;
import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public final class WechatLoginModels {

    private WechatLoginModels() {
    }

    public record CreateRequest(
            @Size(max = 10) List<@Size(max = 64) String> acceptedAgreementVersions) {

        public CreateRequest {
            acceptedAgreementVersions = acceptedAgreementVersions == null
                    ? List.of() : List.copyOf(acceptedAgreementVersions);
        }
    }

    public record Session(
            long id, String publicId, long configurationId,
            String stateHash, String clientIpHash, String oauthCodeHash,
            WechatLoginStatus status, String wechatOpenId, String wechatUnionId,
            String maskedNickname, Long userId, Long userSessionId,
            OffsetDateTime expiresAt, OffsetDateTime confirmedAt,
            OffsetDateTime deliveredAt, long version,
            OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record QrCode(
            String qrCodeId, String qrCodeImageUrl, OffsetDateTime expiresAt) {
    }

    public record Confirmed(
            String maskedNickname, UserSessionResponse session) {
    }

    public record Poll(
            WechatLoginStatus state, Confirmed payload, Integer nextPollAfterMs) {
    }

    public record Identity(String openId, String unionId, String nickname) {
    }

    public record AgreementSnapshot(String documentKey, String documentVersion) {
    }
}
