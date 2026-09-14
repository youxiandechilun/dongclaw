package com.dongclaw.backend.module.settings.mapper;

import com.dongclaw.backend.module.settings.model.SettingsModels;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface ClientSettingsMapper {

    @Insert("""
            INSERT IGNORE INTO user_preferences (public_id, user_id)
            VALUES (#{publicId}, #{userId})
            """)
    int ensurePreferences(
            @Param("publicId") String publicId,
            @Param("userId") long userId);

    @Select("""
            SELECT id, public_id, user_id, language,
                   auto_detect_device_on_startup, launch_on_system_startup,
                   notifications_enabled, default_delivery_format,
                   interface_scale, assistant_tree_accordion,
                   version, created_at, updated_at
            FROM user_preferences
            WHERE user_id = #{userId}
            """)
    SettingsModels.PreferenceRecord preferences(@Param("userId") long userId);

    @Update("""
            UPDATE user_preferences
            SET language = #{request.language},
                auto_detect_device_on_startup = #{request.autoDetectDeviceOnStartup},
                launch_on_system_startup = #{request.launchOnSystemStartup},
                notifications_enabled = #{request.notificationsEnabled},
                default_delivery_format = #{request.defaultDeliveryFormat},
                interface_scale = #{request.interfaceScale},
                assistant_tree_accordion = #{request.assistantTreeAccordion},
                version = version + 1
            WHERE user_id = #{userId} AND version = #{version}
            """)
    int updatePreferences(
            @Param("userId") long userId,
            @Param("version") long version,
            @Param("request") SettingsModels.UpdatePreferences request);

    @Select("""
            SELECT user.nickname, user.phone, user.avatar_resource_public_id,
                   user.wechat_open_id IS NOT NULL AS wechat_bound,
                   (SELECT login.masked_nickname
                    FROM wechat_login_sessions login
                    WHERE login.user_id = user.id
                      AND login.status IN ('SCANNED', 'CONFIRMED')
                    ORDER BY login.confirmed_at DESC, login.id DESC LIMIT 1)
                       AS wechat_masked_nickname,
                   (SELECT request.public_id
                    FROM user_service_requests request
                    WHERE request.user_id = user.id
                      AND request.request_type = 'ACCOUNT_CANCELLATION'
                      AND request.status IN ('SUBMITTED', 'ACCEPTED', 'PROCESSING')
                    LIMIT 1) AS cancellation_request_id
            FROM users user
            WHERE user.id = #{userId}
            """)
    SettingsModels.AccountSecurityRecord accountSecurity(@Param("userId") long userId);

    @Update("""
            UPDATE users
            SET avatar_resource_public_id = #{avatarResourcePublicId}, version = version + 1
            WHERE id = #{userId} AND status = 'ACTIVE'
            """)
    int updateAvatar(
            @Param("userId") long userId,
            @Param("avatarResourcePublicId") String avatarResourcePublicId);

    @Update("""
            UPDATE users
            SET phone = #{phoneNumber}, version = version + 1
            WHERE id = #{userId} AND status = 'ACTIVE'
            """)
    int updatePhone(
            @Param("userId") long userId,
            @Param("phoneNumber") String phoneNumber);

    @Insert("""
            INSERT INTO user_notifications (
                public_id, user_id, category, title, body,
                target_session_id, target_task_id
            ) VALUES (
                #{publicId}, #{userId}, #{category}, #{title}, #{body},
                #{targetSessionId}, #{targetTaskId}
            )
            """)
    int insertNotification(SettingsModels.NotificationCreation creation);

    @Select("""
            SELECT notification.public_id, notification.category,
                   notification.title, notification.body, notification.read_at,
                   notification.created_at,
                   session.public_id AS target_session_public_id,
                   task.public_id AS target_task_public_id
            FROM user_notifications notification
            LEFT JOIN chat_sessions session ON session.id = notification.target_session_id
            LEFT JOIN ai_tasks task ON task.id = notification.target_task_id
            WHERE notification.user_id = #{userId}
              AND (#{category} IS NULL OR notification.category = #{category})
            ORDER BY notification.created_at DESC, notification.id DESC
            LIMIT 100
            """)
    List<SettingsModels.NotificationRecord> notifications(
            @Param("userId") long userId,
            @Param("category") SettingsModels.NotificationCategory category);

    @Update("""
            UPDATE user_notifications
            SET read_at = #{readAt}
            WHERE user_id = #{userId} AND read_at IS NULL
            """)
    int markAllNotificationsRead(
            @Param("userId") long userId,
            @Param("readAt") OffsetDateTime readAt);

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM ai_tasks
                 WHERE user_id = #{userId}
                   AND status IN ('WAITING_LOCAL', 'WAITING_DOWNLOAD'))
                    AS pending_write_count,
                (SELECT COUNT(*) FROM ai_tasks
                 WHERE user_id = #{userId}
                   AND status IN ('CREATED', 'POINTS_RESERVED', 'RUNNING'))
                    AS running_task_count
            """)
    SettingsModels.SafeExitCounts safeExitCounts(@Param("userId") long userId);
}
