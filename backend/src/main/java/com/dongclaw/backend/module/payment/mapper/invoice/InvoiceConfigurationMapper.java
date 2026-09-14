package com.dongclaw.backend.module.payment.mapper.invoice;

import com.dongclaw.backend.module.payment.model.invoice.InvoiceConfigurationModels;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface InvoiceConfigurationMapper {

    String SELECT_FIELDS = """
            SELECT id, public_id, configuration_version, mode, status, enterprise_name,
                   taxpayer_number, contact_email, provider_name, provider_api_uri,
                   credential_public_id, last_validation_code, last_validation_message,
                   last_validated_at, published_at, created_by, version, created_at, updated_at
            FROM invoice_configuration_versions
            """;

    @Select("SELECT COUNT(*) FROM invoice_configuration_versions")
    long count();

    @Select(SELECT_FIELDS + " ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}")
    List<InvoiceConfigurationModels.Record> page(
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select(SELECT_FIELDS + " WHERE public_id = #{id} FOR UPDATE")
    InvoiceConfigurationModels.Record find(@Param("id") String id);

    @Select("SELECT COALESCE(MAX(configuration_version), 0) FROM invoice_configuration_versions FOR UPDATE")
    long maxVersion();

    @Insert("""
            INSERT INTO invoice_configuration_versions (
                public_id, configuration_version, mode, enterprise_name,
                taxpayer_number, contact_email, provider_name, provider_api_uri,
                credential_public_id, created_by
            ) VALUES (
                #{id}, #{number}, #{request.mode}, #{request.enterpriseName},
                #{request.taxpayerNumber}, #{request.contactEmail}, #{request.providerName},
                #{request.providerApiUri}, #{request.credentialId}, #{adminId}
            )
            """)
    int insert(
            @Param("id") String id,
            @Param("number") long number,
            @Param("request") InvoiceConfigurationModels.Create request,
            @Param("adminId") long adminId);

    @Update("""
            UPDATE invoice_configuration_versions
            SET mode = #{request.mode}, status = 'DRAFT',
                enterprise_name = #{request.enterpriseName},
                taxpayer_number = #{request.taxpayerNumber},
                contact_email = #{request.contactEmail},
                provider_name = #{request.providerName},
                provider_api_uri = #{request.providerApiUri},
                credential_public_id = #{request.credentialId},
                last_validation_code = NULL, last_validation_message = NULL,
                last_validated_at = NULL, version = version + 1
            WHERE id = #{id} AND status IN ('DRAFT', 'ERROR') AND version = #{version}
            """)
    int update(
            @Param("id") long id,
            @Param("version") long version,
            @Param("request") InvoiceConfigurationModels.Update request);

    @Update("""
            UPDATE invoice_configuration_versions
            SET status = #{status}, last_validation_code = #{code},
                last_validation_message = #{message}, last_validated_at = #{now},
                version = version + 1
            WHERE id = #{id}
            """)
    int validation(
            @Param("id") long id,
            @Param("status") InvoiceConfigurationModels.Status status,
            @Param("code") String code,
            @Param("message") String message,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE invoice_configuration_versions
            SET status = 'SUPERSEDED', version = version + 1
            WHERE status = 'PUBLISHED'
            """)
    int supersede();

    @Update("""
            UPDATE invoice_configuration_versions
            SET status = 'PUBLISHED', published_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'READY' AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("now") OffsetDateTime now);
}
