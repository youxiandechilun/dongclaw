package com.dongclaw.backend.module.assistant.mapper;

import com.dongclaw.backend.module.assistant.model.custom.metrics.CustomAssistantMetricsRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CustomAssistantMetricsMapper {

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM custom_assistants
                 WHERE status = 'ACTIVE') AS active_assistant_count,
                (SELECT COUNT(*) FROM custom_assistants
                 WHERE status = 'ACTIVE' AND created_at >= CURRENT_DATE)
                    AS created_today_count,
                (SELECT COUNT(*) FROM assistant_wizard_sessions
                 WHERE status = 'COMPLETED') AS completed_wizard_count,
                (SELECT COUNT(*) FROM assistant_wizard_sessions
                 WHERE status IN ('COMPLETED', 'EXPIRED', 'CANCELLED'))
                    AS terminal_wizard_count,
                (SELECT result_code FROM assistant_wizard_ai_calls
                 WHERE succeeded = FALSE GROUP BY result_code
                 ORDER BY COUNT(*) DESC, result_code LIMIT 1)
                    AS most_frequent_failure_code,
                (SELECT COALESCE(AVG(installed_skill_count), 0)
                 FROM custom_assistants WHERE status = 'ACTIVE')
                    AS average_skill_count,
                (SELECT version FROM custom_assistant_creation_settings
                 WHERE singleton_key = 1) AS configuration_version
            """)
    CustomAssistantMetricsRecord aggregate();
}
