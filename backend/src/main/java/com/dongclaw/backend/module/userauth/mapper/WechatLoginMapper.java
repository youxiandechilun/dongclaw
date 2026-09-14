package com.dongclaw.backend.module.userauth.mapper;

import com.dongclaw.backend.module.userauth.model.enums.WechatLoginStatus;
import com.dongclaw.backend.module.userauth.model.wechat.WechatLoginModels;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface WechatLoginMapper {

    String FIELDS = """
            SELECT id, public_id, configuration_id, state_hash, client_ip_hash,
                   oauth_code_hash, status, wechat_open_id, wechat_union_id,
                   masked_nickname, user_id, user_session_id, expires_at,
                   confirmed_at, delivered_at, version, created_at, updated_at
            FROM wechat_login_sessions
            """;

    @Insert("""
            INSERT INTO wechat_login_sessions (
                public_id, configuration_id, state_hash, client_ip_hash,
                status, expires_at
            ) VALUES (
                #{publicId}, #{configurationId}, #{stateHash}, #{clientIpHash},
                'WAITING_SCAN', #{expiresAt}
            )
            """)
    int insert(
            @Param("publicId") String publicId,
            @Param("configurationId") long configurationId,
            @Param("stateHash") String stateHash,
            @Param("clientIpHash") String clientIpHash,
            @Param("expiresAt") OffsetDateTime expiresAt);

    @Insert("""
            INSERT INTO wechat_login_session_agreements (
                session_id, document_key, document_version
            ) VALUES (#{sessionId}, #{documentKey}, #{documentVersion})
            """)
    int insertAgreement(
            @Param("sessionId") long sessionId,
            @Param("documentKey") String documentKey,
            @Param("documentVersion") String documentVersion);

    @Select(FIELDS + " WHERE public_id = #{publicId}")
    WechatLoginModels.Session find(@Param("publicId") String publicId);

    @Select(FIELDS + " WHERE public_id = #{publicId} FOR UPDATE")
    WechatLoginModels.Session findForUpdate(@Param("publicId") String publicId);

    @Select(FIELDS + " WHERE state_hash = #{stateHash} FOR UPDATE")
    WechatLoginModels.Session findByStateHashForUpdate(@Param("stateHash") String stateHash);

    @Select("""
            SELECT document_key, document_version
            FROM wechat_login_session_agreements
            WHERE session_id = #{sessionId}
            ORDER BY document_key
            """)
    List<WechatLoginModels.AgreementSnapshot> agreements(@Param("sessionId") long sessionId);

    @Update("""
            UPDATE wechat_login_sessions
            SET status = 'SCANNED', oauth_code_hash = #{oauthCodeHash},
                wechat_open_id = #{openId}, wechat_union_id = #{unionId},
                masked_nickname = #{maskedNickname}, user_id = #{userId},
                confirmed_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'WAITING_SCAN'
              AND expires_at > #{now} AND version = #{version}
            """)
    int markScanned(
            @Param("id") long id, @Param("version") long version,
            @Param("oauthCodeHash") String oauthCodeHash,
            @Param("openId") String openId, @Param("unionId") String unionId,
            @Param("maskedNickname") String maskedNickname,
            @Param("userId") long userId, @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE wechat_login_sessions
            SET status = 'CONFIRMED', user_session_id = #{userSessionId},
                delivered_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'SCANNED'
              AND delivered_at IS NULL AND version = #{version}
            """)
    int markDelivered(
            @Param("id") long id, @Param("version") long version,
            @Param("userSessionId") long userSessionId,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE wechat_login_sessions
            SET status = 'EXPIRED', version = version + 1
            WHERE id = #{id} AND status IN ('WAITING_SCAN', 'SCANNED')
              AND expires_at <= #{now} AND version = #{version}
            """)
    int expire(
            @Param("id") long id, @Param("version") long version,
            @Param("now") OffsetDateTime now);
}
