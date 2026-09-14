package com.dongclaw.backend.module.skill.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.module.skill.model.response.AdminSkillResponses;
import com.dongclaw.backend.module.skill.service.admin.SkillInstallationAdminQueryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/users/{userId}/skill-installations")
public class AdminUserSkillController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final SkillInstallationAdminQueryService queryService;

    public AdminUserSkillController(SkillInstallationAdminQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public ApiResponse<PageResult<AdminSkillResponses.UserInstallation>> page(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String userId,
            @Valid PageQuery query) {
        return ApiResponse.success(queryService.pageByUser(userId, query));
    }
}
