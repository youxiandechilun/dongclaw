package com.dongclaw.backend.module.system.mapper;

import com.dongclaw.backend.module.system.model.SystemStatusRecords;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;

import java.util.List;

@Mapper
public interface SystemStatusMapper {

    @Select("SELECT 1")
    int ping();

    @SelectProvider(type = SystemStatusSqlProvider.class, method = "dependencyEvidence")
    List<SystemStatusRecords.Evidence> dependencyEvidence();
}
