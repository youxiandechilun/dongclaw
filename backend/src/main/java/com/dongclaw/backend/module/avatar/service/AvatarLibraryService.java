package com.dongclaw.backend.module.avatar.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.avatar.mapper.AvatarResourceMapper;
import com.dongclaw.backend.module.avatar.mapper.AvatarRevisionMapper;
import com.dongclaw.backend.module.avatar.model.record.AvatarContentRecord;
import com.dongclaw.backend.module.avatar.model.record.AvatarResourceRecord;
import com.dongclaw.backend.module.avatar.model.response.ClientAvatarResponses;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AvatarLibraryService {

    private final AvatarResourceMapper resourceMapper;
    private final AvatarRevisionMapper revisionMapper;

    public AvatarLibraryService(
            AvatarResourceMapper resourceMapper,
            AvatarRevisionMapper revisionMapper) {
        this.resourceMapper = resourceMapper;
        this.revisionMapper = revisionMapper;
    }

    @Transactional(readOnly = true)
    public ClientAvatarResponses.Library clientLibrary(String knownVersion) {
        final String currentVersion = Long.toString(revisionMapper.currentVersion());
        final List<AvatarResourceRecord> resources = resourceMapper.listActiveLibrary();
        final List<ClientAvatarResponses.Resource> responseResources = resources.stream()
                .map(this::clientResponse).toList();
        final String note = currentVersion.equals(knownVersion)
                ? "头像库版本未变化" : null;
        return new ClientAvatarResponses.Library(currentVersion, responseResources, note);
    }

    @Transactional(readOnly = true)
    public AvatarContentRecord publicContent(String avatarId) {
        final AvatarContentRecord content = resourceMapper.findPublicContent(avatarId);
        if (content == null) {
            throw notFound();
        }
        return content;
    }

    private ClientAvatarResponses.Resource clientResponse(AvatarResourceRecord resource) {
        return new ClientAvatarResponses.Resource(
                resource.publicId(), publicUrl(resource), resource.label());
    }

    private String publicUrl(AvatarResourceRecord resource) {
        return "/api/public/v1/avatar-resources/" + resource.publicId()
                + "/content?v=" + resource.resourceVersion();
    }

    private BusinessException notFound() {
        return new BusinessException(BusinessCode.AVATAR_RESOURCE_NOT_FOUND,
                "头像资源不存在");
    }
}
