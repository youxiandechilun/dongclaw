package com.dongclaw.backend.module.ai.provider;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import com.dongclaw.backend.module.ai.provider.adapter.AiServiceAdapter;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AiAdapterRegistry {

    private final List<AiServiceAdapter> adapters;

    public AiAdapterRegistry(List<AiServiceAdapter> adapters) {
        this.adapters = List.copyOf(adapters);
    }

    public AiServiceAdapter required(AiConnectionProtocol protocol) {
        return adapters.stream()
                .filter(adapter -> adapter.protocol() == protocol)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("未注册的 AI 服务协议适配器：" + protocol));
    }
}
