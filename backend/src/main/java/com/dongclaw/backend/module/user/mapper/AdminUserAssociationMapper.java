package com.dongclaw.backend.module.user.mapper;

import com.dongclaw.backend.module.user.model.record.UserCustomAssistantSummaryRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdminUserAssociationMapper {

    @Select("""
            SELECT account.public_id AS user_public_id,
                   (SELECT COUNT(*) FROM custom_assistants assistant
                    WHERE assistant.user_id = account.id) AS total_assistants,
                   (SELECT COUNT(*) FROM custom_assistants assistant
                    WHERE assistant.user_id = account.id AND assistant.status = 'ACTIVE')
                       AS active_assistants,
                   (SELECT COUNT(*) FROM custom_assistants assistant
                    WHERE assistant.user_id = account.id AND assistant.status = 'DELETED')
                       AS deleted_assistants,
                   (SELECT COUNT(*) FROM skill_installations installation
                    WHERE installation.user_id = account.id) AS total_installed_skills,
                   (SELECT COUNT(*) FROM skill_installations installation
                    WHERE installation.user_id = account.id
                      AND installation.status IN ('ACTIVE', 'DISABLED'))
                       AS active_installed_skills,
                   (SELECT COUNT(*) FROM ai_tasks task
                    WHERE task.user_id = account.id AND task.assistant_type = 'CUSTOM')
                       AS total_tasks,
                   (SELECT COUNT(*) FROM ai_tasks task
                    WHERE task.user_id = account.id AND task.assistant_type = 'CUSTOM'
                      AND task.status IN ('SUCCEEDED', 'SETTLED')) AS successful_tasks,
                   (SELECT MAX(assistant.created_at) FROM custom_assistants assistant
                    WHERE assistant.user_id = account.id) AS last_assistant_created_at
            FROM users account WHERE account.public_id = #{userId}
            """)
    UserCustomAssistantSummaryRecord customAssistantSummary(
            @Param("userId") String userId);
}
