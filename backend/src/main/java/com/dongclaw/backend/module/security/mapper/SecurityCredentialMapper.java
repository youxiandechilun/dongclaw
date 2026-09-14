package com.dongclaw.backend.module.security.mapper;

import com.dongclaw.backend.module.security.model.enums.SecurityCredentialStatus;
import com.dongclaw.backend.module.security.model.record.SecurityCredentialCreation;
import com.dongclaw.backend.module.security.model.record.SecurityCredentialMetadataRecord;
import com.dongclaw.backend.module.security.model.record.SecurityCredentialRecord;
import com.dongclaw.backend.module.security.model.record.SecurityCredentialRotationCreation;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialPageQuery;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface SecurityCredentialMapper {

    @SelectProvider(type = SecurityCredentialSqlProvider.class, method = "pageBy")
    List<SecurityCredentialMetadataRecord> pageBy(SecurityCredentialPageQuery query);

    @SelectProvider(type = SecurityCredentialSqlProvider.class, method = "countBy")
    long countBy(SecurityCredentialPageQuery query);

    @Select("""
            SELECT id, public_id, purpose, status, masked_summary, cipher_algorithm,
                   key_version, nonce, encrypted_value, rotated_from_id, expires_at,
                   last_validated_at, revoked_at, created_by, version, created_at, updated_at
            FROM security_credentials
            WHERE public_id = #{publicId}
            """)
    SecurityCredentialRecord findByPublicId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO security_credentials (
                public_id, purpose, status, masked_summary, cipher_algorithm,
                key_version, nonce, encrypted_value, rotated_from_id, expires_at, created_by
            )
            VALUES (
                #{publicId}, #{purpose}, #{status}, #{maskedSummary}, #{cipherAlgorithm},
                #{keyVersion}, #{nonce}, #{encryptedValue}, #{rotatedFromId}, #{expiresAt}, #{createdBy}
            )
            """)
    int insert(SecurityCredentialCreation creation);

    @Update("""
            UPDATE security_credentials
            SET status = #{targetStatus},
                version = version + 1
            WHERE id = #{id}
              AND status = #{expectedStatus}
              AND version = #{version}
            """)
    int updateStatus(
            @Param("id") long id,
            @Param("expectedStatus") SecurityCredentialStatus expectedStatus,
            @Param("targetStatus") SecurityCredentialStatus targetStatus,
            @Param("version") long version);

    @Insert("""
            INSERT INTO security_credential_rotations (
                public_id, previous_credential_id, new_credential_id, reason, administrator_id
            )
            VALUES (
                #{publicId}, #{previousCredentialId}, #{newCredentialId}, #{reason}, #{administratorId}
            )
            """)
    int insertRotation(SecurityCredentialRotationCreation creation);
}
