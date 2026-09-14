package com.dongclaw.backend.module.skill.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.skill.model.request.admin.SkillCategoryCreateRequest;
import com.dongclaw.backend.module.skill.model.response.AdminSkillResponses;
import com.dongclaw.backend.module.skill.service.admin.SkillAdminService;
import com.dongclaw.backend.module.skill.service.admin.SkillMarkdownImportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/admin/v1")
public class AdminSkillController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final SkillAdminService skillService;
    private final SkillMarkdownImportService importService;

    public AdminSkillController(
            SkillAdminService skillService,
            SkillMarkdownImportService importService) {
        this.skillService = skillService;
        this.importService = importService;
    }

    @GetMapping("/skills")
    public ApiResponse<PageResult<AdminSkillResponses.ListItem>> page(
            @Valid PageQuery query) {
        return ApiResponse.success(skillService.page(query));
    }

    @PostMapping(value = "/skills/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AdminSkillResponses.Detail>> importSkill(
            @RequestPart("categoryId") @Pattern(regexp = PUBLIC_ID_PATTERN) String categoryId,
            @RequestPart("skillFile") MultipartFile skillFile,
            @RequestPart("icon") MultipartFile icon,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                importService.importAndPublish(
                        categoryId, skillFile, icon, RequestContext.administrator(),
                        ClientIpResolver.resolve(servletRequest))));
    }

    @GetMapping("/skills/{skillId}")
    public ApiResponse<AdminSkillResponses.Detail> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String skillId) {
        return ApiResponse.success(skillService.detail(skillId));
    }

    @PostMapping("/skills/{skillId}/pause")
    public ApiResponse<AdminSkillResponses.Detail> pause(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String skillId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(skillService.pause(
                skillId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/skills/{skillId}/remove")
    public ApiResponse<AdminSkillResponses.Detail> remove(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String skillId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(skillService.remove(
                skillId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @GetMapping("/skill-categories")
    public ApiResponse<List<AdminSkillResponses.Category>> categories() {
        return ApiResponse.success(skillService.categories());
    }

    @PostMapping("/skill-categories")
    public ResponseEntity<ApiResponse<AdminSkillResponses.Category>> createCategory(
            @Valid @RequestBody SkillCategoryCreateRequest request,
            HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                skillService.createCategory(request, RequestContext.administrator(),
                        ClientIpResolver.resolve(servletRequest))));
    }
}
