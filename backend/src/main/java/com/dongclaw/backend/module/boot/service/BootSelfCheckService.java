package com.dongclaw.backend.module.boot.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.boot.model.BootSelfCheckModels;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class BootSelfCheckService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final Set<BootSelfCheckModels.ItemKey> SERVER_ITEMS = Set.of(
            BootSelfCheckModels.ItemKey.DEVICE_AUTHORIZATION,
            BootSelfCheckModels.ItemKey.NETWORK_SERVICE);

    public BootSelfCheckModels.Report check(
            UserPrincipal principal,
            BootSelfCheckModels.Request request) {
        final EnumMap<BootSelfCheckModels.ItemKey, BootSelfCheckModels.LocalResult> local =
                validatedLocalResults(request.localResults());
        final BootSelfCheckModels.LocalResult licenseResult = local.get(
                BootSelfCheckModels.ItemKey.DEVICE_AUTHORIZATION);
        final boolean licenseValid = licenseResult != null
                && licenseResult.state() == BootSelfCheckModels.State.PASSED;
        final boolean deviceAuthorized = licenseValid
                && request.deviceFingerprint() != null
                && request.deviceFingerprint().matches("[0-9a-f]{64}");
        final List<BootSelfCheckModels.Item> items = new ArrayList<>();
        for (BootSelfCheckModels.ItemKey key : BootSelfCheckModels.ItemKey.values()) {
            items.add(SERVER_ITEMS.contains(key)
                    ? serverItem(key, licenseResult, deviceAuthorized)
                    : localItem(key, local.get(key)));
        }
        final boolean localReady = items.stream()
                .noneMatch(item -> item.state() == BootSelfCheckModels.State.FAILED
                        || item.state() == BootSelfCheckModels.State.PENDING
                        || item.state() == BootSelfCheckModels.State.RUNNING);
        final List<BootSelfCheckModels.Capability> capabilities = List.of(
                new BootSelfCheckModels.Capability(
                        "DEVICE_AUTHORIZATION", "U 盘授权", deviceAuthorized),
                new BootSelfCheckModels.Capability(
                        "LOCAL_RUNTIME", "本地运行环境", localReady));
        final boolean allPassed = items.stream().allMatch(item ->
                item.state() == BootSelfCheckModels.State.PASSED
                        || item.state() == BootSelfCheckModels.State.SKIPPED);
        return new BootSelfCheckModels.Report(
                OffsetDateTime.now(BUSINESS_ZONE), items, capabilities,
                allPassed, diagnosticText(items));
    }

    private EnumMap<BootSelfCheckModels.ItemKey, BootSelfCheckModels.LocalResult>
    validatedLocalResults(List<BootSelfCheckModels.LocalResult> results) {
        final EnumMap<BootSelfCheckModels.ItemKey, BootSelfCheckModels.LocalResult> indexed =
                new EnumMap<>(BootSelfCheckModels.ItemKey.class);
        final Set<BootSelfCheckModels.ItemKey> duplicates = new HashSet<>();
        for (BootSelfCheckModels.LocalResult result : results) {
            if (indexed.put(result.key(), result) != null) {
                duplicates.add(result.key());
            }
        }
        if (!duplicates.isEmpty()) {
            throw new BusinessException(
                    BusinessCode.COMMON_VALIDATION_FAILED,
                    "启动自检结果包含重复项目");
        }
        return indexed;
    }

    private BootSelfCheckModels.Item serverItem(
            BootSelfCheckModels.ItemKey key,
            BootSelfCheckModels.LocalResult licenseResult,
            boolean deviceAuthorized) {
        return switch (key) {
            case DEVICE_AUTHORIZATION -> licenseResult == null
                    ? item(key, BootSelfCheckModels.State.FAILED,
                    "未收到 license.key 检测结果", null,
                    List.of("确认 license.key 位于客户端同级目录后重新自检"))
                    : licenseResult.state() != BootSelfCheckModels.State.PASSED
                    ? item(key, licenseResult.state(), "U 盘授权文件校验失败",
                    licenseResult.technicalDetail(),
                    List.of("重新部署正确的 license.key 后重新自检"))
                    : deviceAuthorized
                    ? item(key, BootSelfCheckModels.State.PASSED,
                    "U 盘授权有效", licenseResult.technicalDetail(), List.of())
                    : item(key, BootSelfCheckModels.State.FAILED,
                    "license.key 已读取，但无法确认当前 U 盘卷指纹",
                    licenseResult.technicalDetail(),
                    List.of("确认客户端从 license.key 所在 U 盘启动后重新自检"));
            case NETWORK_SERVICE -> item(key, BootSelfCheckModels.State.PASSED,
                    "云端服务连接正常", null, List.of());
            default -> throw new IllegalArgumentException("不是服务端自检项目：" + key);
        };
    }

    private BootSelfCheckModels.Item localItem(
            BootSelfCheckModels.ItemKey key,
            BootSelfCheckModels.LocalResult local) {
        if (local == null) {
            return item(key, BootSelfCheckModels.State.FAILED,
                    "未收到 Windows 客户端检测结果", null,
                    List.of("重新运行客户端本地自检"));
        }
        final String summary = switch (local.state()) {
            case PASSED -> "本地检测通过";
            case WARNING -> "本地检测存在警告";
            case FAILED -> "本地检测失败";
            case SKIPPED -> "本地检测已跳过";
            case PENDING -> "本地检测尚未开始";
            case RUNNING -> "本地检测仍在进行";
        };
        final List<String> actions = local.state() == BootSelfCheckModels.State.FAILED
                ? List.of("查看技术详情并在客户端重新检测") : List.of();
        return item(key, local.state(), summary, local.technicalDetail(), actions);
    }

    private BootSelfCheckModels.Item item(
            BootSelfCheckModels.ItemKey key,
            BootSelfCheckModels.State state,
            String summary,
            String detail,
            List<String> actions) {
        return new BootSelfCheckModels.Item(
                key, label(key), state, summary, detail, actions);
    }

    private String label(BootSelfCheckModels.ItemKey key) {
        return switch (key) {
            case DEVICE_AUTHORIZATION -> "U 盘授权";
            case PORTABLE_ROOT -> "便携运行目录";
            case WORKSPACE_WRITABLE -> "工作目录可写";
            case RESULT_STORAGE -> "成果存储与索引";
            case FREE_SPACE -> "可用空间";
            case CLIENT_COMPONENTS -> "客户端组件";
            case FILE_INTEGRITY -> "文件完整性";
            case PYTHON_RUNTIME -> "内置 Python";
            case RIPGREP -> "内置 rg";
            case OFFICE_PYTHON_PACKAGES -> "文档生成组件";
            case MEDIA_TOOLS -> "视频剪辑组件";
            case TOOL_INTEGRITY -> "U 盘工具完整性";
            case NETWORK_SERVICE -> "网络服务";
        };
    }

    private String diagnosticText(List<BootSelfCheckModels.Item> items) {
        return items.stream()
                .map(item -> item.key() + "=" + item.state()
                        + (item.technicalDetail() == null
                        ? "" : "（" + item.technicalDetail() + "）"))
                .reduce((left, right) -> left + System.lineSeparator() + right)
                .orElse("");
    }
}
