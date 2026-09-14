package com.dongclaw.backend.module.message.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.message.mapper.provider.MessageDeliverySqlProvider;
import com.dongclaw.backend.module.message.model.delivery.MessageDeliveryCreation;
import com.dongclaw.backend.module.message.model.delivery.MessageDeliveryRecord;
import com.dongclaw.backend.module.message.model.delivery.MessageDeliveryResult;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface MessageDeliveryMapper {

    @SelectProvider(type = MessageDeliverySqlProvider.class, method = "page")
    List<MessageDeliveryRecord> page(PageQuery query);

    @Select("SELECT COUNT(*) FROM message_deliveries")
    long count();

    @SelectProvider(type = MessageDeliverySqlProvider.class, method = "findByPublicId")
    MessageDeliveryRecord findByPublicId(@Param("publicId") String publicId);

    @Select("SELECT id FROM message_deliveries WHERE public_id = #{publicId}")
    Long findIdByPublicId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO message_deliveries (
                public_id, configuration_id, template_id, delivery_type, message_purpose,
                recipient_hash, recipient_masked, request_ip_hash, status,
                estimated_cost_micros_yuan, request_id
            )
            VALUES (
                #{publicId}, #{configurationId}, #{templateId}, #{deliveryType}, #{messagePurpose},
                #{recipientHash}, #{recipientMasked}, #{requestIpHash}, #{status},
                #{estimatedCostMicrosYuan}, #{requestId}
            )
            """)
    int insert(MessageDeliveryCreation creation);

    @Update("""
            UPDATE message_deliveries
            SET status = 'SENT',
                provider_request_id = #{result.providerRequestId},
                provider_message_id = #{result.providerMessageId},
                provider_result_code = #{result.providerResultCode},
                provider_result_message = #{result.providerResultMessage},
                sent_at = #{sentAt}
            WHERE id = #{id}
              AND status = 'PENDING'
            """)
    int markSent(
            @Param("id") long id,
            @Param("result") MessageDeliveryResult result,
            @Param("sentAt") OffsetDateTime sentAt);

    @Update("""
            UPDATE message_deliveries
            SET status = 'FAILED',
                provider_request_id = #{result.providerRequestId},
                provider_message_id = #{result.providerMessageId},
                provider_result_code = #{result.providerResultCode},
                provider_result_message = #{result.providerResultMessage},
                failed_at = #{failedAt}
            WHERE id = #{id}
              AND status = 'PENDING'
            """)
    int markFailed(
            @Param("id") long id,
            @Param("result") MessageDeliveryResult result,
            @Param("failedAt") OffsetDateTime failedAt);
}
