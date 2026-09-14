package com.dongclaw.backend.module.message.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.message.mapper.provider.MessageTemplateSqlProvider;
import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;
import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;
import com.dongclaw.backend.module.message.model.template.MessageTemplateCreation;
import com.dongclaw.backend.module.message.model.template.MessageTemplateRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface MessageTemplateMapper {

    @SelectProvider(type = MessageTemplateSqlProvider.class, method = "page")
    List<MessageTemplateRecord> page(PageQuery query);

    @Select("SELECT COUNT(*) FROM message_templates")
    long count();

    @SelectProvider(type = MessageTemplateSqlProvider.class, method = "findByConfigurationAndPurpose")
    MessageTemplateRecord findByConfigurationAndPurpose(
            @Param("configurationId") long configurationId,
            @Param("purpose") MessageTemplatePurpose purpose);

    @Insert("""
            INSERT INTO message_templates (
                public_id, configuration_id, template_purpose,
                provider_template_code, sms_signature, review_status
            )
            VALUES (
                #{publicId}, #{configurationId}, #{templatePurpose},
                #{providerTemplateCode}, #{smsSignature}, #{reviewStatus}
            )
            """)
    int insert(MessageTemplateCreation creation);

    @Update("""
            UPDATE message_templates
            SET provider_template_code = #{providerTemplateCode},
                sms_signature = #{smsSignature},
                review_status = 'UNKNOWN',
                provider_status_code = NULL,
                validation_message = NULL,
                last_validated_at = NULL
            WHERE configuration_id = #{configurationId}
              AND template_purpose = #{purpose}
            """)
    int resetDefinition(
            @Param("configurationId") long configurationId,
            @Param("purpose") MessageTemplatePurpose purpose,
            @Param("providerTemplateCode") String providerTemplateCode,
            @Param("smsSignature") String smsSignature);

    @Update("""
            UPDATE message_templates
            SET review_status = #{reviewStatus},
                provider_status_code = #{providerStatusCode},
                validation_message = #{validationMessage},
                last_validated_at = #{validatedAt}
            WHERE configuration_id = #{configurationId}
              AND template_purpose = #{purpose}
            """)
    int updateReview(
            @Param("configurationId") long configurationId,
            @Param("purpose") MessageTemplatePurpose purpose,
            @Param("reviewStatus") MessageTemplateReviewStatus reviewStatus,
            @Param("providerStatusCode") String providerStatusCode,
            @Param("validationMessage") String validationMessage,
            @Param("validatedAt") OffsetDateTime validatedAt);
}
