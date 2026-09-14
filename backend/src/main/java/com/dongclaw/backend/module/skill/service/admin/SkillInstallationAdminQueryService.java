package com.dongclaw.backend.module.skill.service.admin;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.module.skill.mapper.AdminSkillInstallationMapper;
import com.dongclaw.backend.module.skill.model.record.SkillInstallationRecords;
import com.dongclaw.backend.module.skill.model.response.AdminSkillResponses;
import com.dongclaw.backend.module.user.service.AdminUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SkillInstallationAdminQueryService {

    private final AdminSkillInstallationMapper installationMapper;
    private final AdminUserService adminUserService;

    public SkillInstallationAdminQueryService(
            AdminSkillInstallationMapper installationMapper,
            AdminUserService adminUserService) {
        this.installationMapper = installationMapper;
        this.adminUserService = adminUserService;
    }

    @Transactional(readOnly = true)
    public PageResult<AdminSkillResponses.UserInstallation> pageByUser(
            String userId, PageQuery query) {
        adminUserService.detail(userId);
        final long total = installationMapper.countByUser(userId);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                installationMapper.pageByUser(userId, query).stream()
                        .map(this::response)
                        .toList(),
                query.pageNo(), query.pageSize(), total);
    }

    private AdminSkillResponses.UserInstallation response(
            SkillInstallationRecords.Installation installation) {
        return new AdminSkillResponses.UserInstallation(
                installation.publicId(), installation.skillPublicId(),
                installation.skillName(), installation.semanticVersion(),
                installation.latestVersion(), installation.status(),
                installation.enabled(), installation.assistantPublicId(),
                installation.assistantName(), installation.installedPackageSha256(),
                installation.completedAt(), installation.createdAt(),
                installation.updatedAt());
    }
}
