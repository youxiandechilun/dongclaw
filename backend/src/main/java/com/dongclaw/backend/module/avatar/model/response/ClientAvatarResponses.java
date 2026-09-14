package com.dongclaw.backend.module.avatar.model.response;

import java.util.List;

public final class ClientAvatarResponses {

    private ClientAvatarResponses() {
    }

    public record Resource(String resourceId, String url, String label) {
    }

    public record Library(String libraryVersion, List<Resource> resources, String note) {

        public Library {
            resources = List.copyOf(resources);
        }
    }
}
