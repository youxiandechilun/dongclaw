package com.dongclaw.backend.module.message.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.message.mapper.provider.MessageProviderSqlProvider;
import com.dongclaw.backend.module.message.model.enums.MessageChannelType;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;
import com.dongclaw.backend.module.message.model.provider.MessageProviderCatalogRecord;
import com.dongclaw.backend.module.message.model.provider.MessageProviderRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;

import java.util.List;

@Mapper
public interface MessageProviderMapper {

    @Select("""
            SELECT id, public_id, provider_code, provider_name, channel_type
            FROM message_providers
            WHERE provider_code = #{providerCode}
            FOR UPDATE
            """)
    MessageProviderCatalogRecord findByCodeForUpdate(
            @Param("providerCode") MessageProviderCode providerCode);

    @Insert("""
            INSERT INTO message_providers (
                public_id, provider_code, provider_name, channel_type
            )
            VALUES (
                #{publicId}, #{providerCode}, #{providerName}, #{channelType}
            )
            ON DUPLICATE KEY UPDATE provider_code = VALUES(provider_code)
            """)
    int ensure(
            @Param("publicId") String publicId,
            @Param("providerCode") MessageProviderCode providerCode,
            @Param("providerName") String providerName,
            @Param("channelType") MessageChannelType channelType);

    @SelectProvider(type = MessageProviderSqlProvider.class, method = "page")
    List<MessageProviderRecord> page(PageQuery query);

    @Select("SELECT COUNT(*) FROM message_providers")
    long count();
}
