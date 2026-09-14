package com.dongclaw.backend.module.userauth.mapper;

import com.dongclaw.backend.module.userauth.model.configuration.RequiredAgreementCreation;
import com.dongclaw.backend.module.userauth.model.configuration.RequiredAgreementRecord;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface RequiredAgreementMapper {

    @Select("""
            SELECT document_key, document_version
            FROM user_auth_required_agreements
            WHERE configuration_id = #{configurationId}
            ORDER BY id ASC
            """)
    List<RequiredAgreementRecord> findByConfigurationId(
            @Param("configurationId") long configurationId);

    @Insert("""
            INSERT INTO user_auth_required_agreements (
                public_id, configuration_id, document_key, document_version
            )
            VALUES (
                #{publicId}, #{configurationId}, #{documentKey}, #{documentVersion}
            )
            """)
    int insert(RequiredAgreementCreation creation);

    @Delete("""
            DELETE FROM user_auth_required_agreements
            WHERE configuration_id = #{configurationId}
            """)
    int deleteByConfigurationId(@Param("configurationId") long configurationId);
}
