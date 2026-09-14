package com.dongclaw.backend.module.content.mapper;

import com.dongclaw.backend.module.content.model.ContentCommands;
import com.dongclaw.backend.module.content.model.ContentEnums;
import com.dongclaw.backend.module.content.model.ContentRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface LegalDocumentMapper {

    String FIELDS = """
            SELECT id, public_id, document_key, document_type, document_version,
                   title, summary, body_html, requires_reconfirmation,
                   minimum_client_version, audience, status, effective_at,
                   published_at, superseded_at, version, created_at, updated_at
            FROM legal_documents
            """;

    @Insert("""
            INSERT INTO legal_documents (
                public_id, document_key, document_type, document_version,
                title, summary, body_html, requires_reconfirmation,
                minimum_client_version, audience, effective_at, created_by
            ) VALUES (
                #{publicId}, #{documentKey}, #{documentType}, #{documentVersion},
                #{title}, #{summary}, #{bodyHtml}, #{requiresReconfirmation},
                #{minimumClientVersion}, #{audience}, #{effectiveAt}, #{createdBy}
            )
            """)
    int insert(ContentCommands.CreateLegal creation);

    @Select(FIELDS + " WHERE public_id = #{publicId}")
    ContentRecords.LegalDocument find(@Param("publicId") String publicId);

    @Select(FIELDS + " WHERE public_id = #{publicId} FOR UPDATE")
    ContentRecords.LegalDocument findForUpdate(@Param("publicId") String publicId);

    @Select(FIELDS + " ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}")
    List<ContentRecords.LegalDocument> page(
            @Param("limit") int limit, @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM legal_documents")
    long count();

    @Update("""
            UPDATE legal_documents
            SET title = #{title}, summary = #{summary}, body_html = #{bodyHtml},
                requires_reconfirmation = #{requiresReconfirmation},
                minimum_client_version = #{minimumClientVersion}, audience = #{audience},
                effective_at = #{effectiveAt}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int update(
            @Param("id") long id, @Param("version") long version,
            @Param("title") String title, @Param("summary") String summary,
            @Param("bodyHtml") String bodyHtml,
            @Param("requiresReconfirmation") boolean requiresReconfirmation,
            @Param("minimumClientVersion") String minimumClientVersion,
            @Param("audience") ContentEnums.Audience audience,
            @Param("effectiveAt") OffsetDateTime effectiveAt);

    @Update("""
            UPDATE legal_documents SET status = 'READY_TO_PUBLISH', version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int markReady(@Param("id") long id, @Param("version") long version);

    @Select(FIELDS + " WHERE status = 'READY_TO_PUBLISH' AND effective_at <= #{now} ORDER BY effective_at, id")
    List<ContentRecords.LegalDocument> due(@Param("now") OffsetDateTime now);

    @Update("""
            UPDATE legal_documents
            SET status = 'SUPERSEDED', superseded_at = #{now}, version = version + 1
            WHERE document_key = #{documentKey} AND status = 'PUBLISHED'
            """)
    int supersedePublished(
            @Param("documentKey") String documentKey, @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE legal_documents
            SET status = 'PUBLISHED', published_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'READY_TO_PUBLISH' AND effective_at <= #{now}
            """)
    int activate(@Param("id") long id, @Param("now") OffsetDateTime now);

    @Select(FIELDS + " WHERE document_key = #{documentKey} AND status = 'PUBLISHED' AND effective_at <= #{now}")
    ContentRecords.LegalDocument published(
            @Param("documentKey") String documentKey, @Param("now") OffsetDateTime now);

    @Select("""
            SELECT document.document_key, document.title,
                   document.document_version,
                   document.requires_reconfirmation,
                   (SELECT COUNT(*) FROM user_agreement_acceptances acceptance
                    WHERE acceptance.user_id = #{userId}
                      AND acceptance.document_key = document.document_key
                      AND acceptance.document_version = document.document_version)
                       AS accepted_exact_count,
                   (SELECT COUNT(*) FROM user_agreement_acceptances acceptance
                    WHERE acceptance.user_id = #{userId}
                      AND acceptance.document_key = document.document_key)
                       AS accepted_any_count
            FROM legal_documents document
            INNER JOIN users user ON user.id = #{userId}
            WHERE document.status = 'PUBLISHED' AND document.effective_at <= #{now}
              AND (document.audience = 'ALL_USERS'
                   OR (document.audience = 'NEW_USERS' AND user.created_at >= document.published_at)
                   OR (document.audience = 'EXISTING_USERS' AND user.created_at < document.published_at))
            ORDER BY document.document_key
            """)
    List<ContentRecords.RequiredAgreement> required(
            @Param("userId") long userId, @Param("now") OffsetDateTime now);

    @Select("""
            SELECT document_key, title, document_version, requires_reconfirmation,
                   0 AS accepted_exact_count, 0 AS accepted_any_count
            FROM legal_documents
            WHERE status = 'PUBLISHED' AND effective_at <= #{now}
              AND audience IN ('ALL_USERS', 'NEW_USERS')
            ORDER BY document_key
            """)
    List<ContentRecords.RequiredAgreement> requiredForAnonymous(
            @Param("now") OffsetDateTime now);

    @Insert("""
            INSERT IGNORE INTO user_agreement_acceptances (
                public_id, user_id, document_key, document_version, accepted_at
            ) VALUES (#{publicId}, #{userId}, #{documentKey}, #{documentVersion}, #{acceptedAt})
            """)
    int accept(
            @Param("publicId") String publicId, @Param("userId") long userId,
            @Param("documentKey") String documentKey,
            @Param("documentVersion") String documentVersion,
            @Param("acceptedAt") OffsetDateTime acceptedAt);
}
