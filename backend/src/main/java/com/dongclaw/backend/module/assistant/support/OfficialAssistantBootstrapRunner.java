package com.dongclaw.backend.module.assistant.support;

import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantStatus;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantUpdateRequest;
import com.dongclaw.backend.module.assistant.model.response.official.OfficialAssistantResponse;
import com.dongclaw.backend.module.assistant.service.official.OfficialAssistantImportService;
import com.dongclaw.backend.module.assistant.service.official.OfficialAssistantService;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
public class OfficialAssistantBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(OfficialAssistantBootstrapRunner.class);
    private static final String COMMAND_OPTION = "dongclaw.command";
    private static final String IMPORT_COMMAND = "import-official-assistants";
    private static final String CATALOG_HEADER = String.join(",",
            "assistant_slug", "assistant_code", "display_name", "avatar",
            "scene_code", "billing_rule_key", "sort_order", "skill_dirs");

    private final OfficialAssistantImportService importService;
    private final OfficialAssistantService assistantService;
    private final AdminAccountMapper adminAccountMapper;

    public OfficialAssistantBootstrapRunner(
            OfficialAssistantImportService importService,
            OfficialAssistantService assistantService,
            AdminAccountMapper adminAccountMapper) {
        this.importService = importService;
        this.assistantService = assistantService;
        this.adminAccountMapper = adminAccountMapper;
    }

    @Override
    public void run(ApplicationArguments arguments) throws IOException {
        if (!isImportCommand(arguments)) {
            return;
        }
        final Path assetsRoot = requiredDirectory("DONGCLAW_OFFICIAL_ASSETS_ROOT");
        final AdminPrincipal principal = principal(requiredEnvironment("DONGCLAW_ADMIN_USERNAME"));
        final List<AssistantSpec> specs = readCatalog(
                assetsRoot.resolve("official-skills").resolve("catalog.csv"));
        int imported = 0;
        int skipped = 0;
        for (AssistantSpec spec : specs) {
            final Path assistantRoot = assetsRoot.resolve("official-skills").resolve(spec.slug());
            final List<MultipartFile> skills = new ArrayList<>();
            for (String directory : spec.skillDirectories()) {
                final Path skillPath = directory.startsWith("@")
                        ? assetsRoot.resolve("official-skills")
                        .resolve(directory.substring(1)).resolve("SKILL.md")
                        : assistantRoot.resolve(directory).resolve("SKILL.md");
                skills.add(PathMultipartFile.skill(skillPath));
            }
            final OfficialAssistantResponse existing = assistantService.page(
                            new PageQuery(1, 100, "sortOrder", SortDirection.ASC))
                    .items().stream().filter(item -> spec.code().equals(item.code()))
                    .findFirst().orElse(null);
            if (existing != null) {
                updateExisting(existing, skills, principal);
                skipped++;
                continue;
            }
            final MultipartFile avatar = PathMultipartFile.avatar(assetsRoot.resolve(spec.avatar()));
            final var response = importService.importDraft(
                    spec.sceneCode(), spec.billingRuleKey(), spec.sortOrder(), skills,
                    avatar, principal, "127.0.0.1");
            if (!response.code().equals(spec.code())
                    || response.builtInSkillCount() != skills.size()) {
                throw new IllegalStateException("官方 dong虾导入结果与目录不一致：" + spec.name());
            }
            imported++;
            log.info("官方 dong虾草稿导入完成 code={} name={} skillCount={}",
                    response.code(), response.name(), response.builtInSkillCount());
        }
        log.info("官方 dong虾草稿导入结束 imported={} skipped={} total={}",
                imported, skipped, specs.size());
    }

    private void updateExisting(
            OfficialAssistantResponse current,
            List<MultipartFile> skills,
            AdminPrincipal principal) {
        final OfficialAssistantResponse draft = current.status() == OfficialAssistantStatus.DRAFT
                ? current
                : assistantService.update(current.assistantId(), new OfficialAssistantUpdateRequest(
                current.name(), current.roleSummary(), current.roleInstruction(), current.greeting(),
                current.sceneCode(), current.billingRuleKey(), current.avatarUrl(),
                Long.parseLong(current.avatarResourceVersion()), current.sortOrder(),
                Long.parseLong(current.version())), principal, "127.0.0.1");
        final OfficialAssistantResponse replaced = importService.replaceSkills(
                draft.assistantId(), Long.parseLong(draft.version()),
                skills, principal, "127.0.0.1");
        final OfficialAssistantResponse published = assistantService.publish(
                replaced.assistantId(), principal, "127.0.0.1");
        if (published.builtInSkillCount() != skills.size()) {
            throw new IllegalStateException("官方 dong虾 Skill 更新数量不一致：" + current.name());
        }
        log.info("官方 dong虾 Skill 已更新并发布 code={} name={} skillCount={}",
                published.code(), published.name(), published.builtInSkillCount());
    }

    private boolean isImportCommand(ApplicationArguments arguments) {
        final List<String> values = arguments.getOptionValues(COMMAND_OPTION);
        return values != null && values.contains(IMPORT_COMMAND);
    }

    private AdminPrincipal principal(String username) {
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        if (account == null || account.status() != AdminStatus.ACTIVE) {
            throw new IllegalStateException("导入操作要求有效管理员：" + username);
        }
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "local-official-assistant-bootstrap", OffsetDateTime.now().plusHours(1));
    }

    private List<AssistantSpec> readCatalog(Path catalog) throws IOException {
        final List<String> lines = Files.readAllLines(requiredFile(catalog), StandardCharsets.UTF_8);
        if (lines.size() != 11 || !CATALOG_HEADER.equals(lines.getFirst())) {
            throw new IllegalStateException("官方 dong虾目录必须包含表头和十条配置");
        }
        final List<AssistantSpec> result = new ArrayList<>();
        for (int index = 1; index < lines.size(); index++) {
            final String[] values = lines.get(index).split(",", 8);
            if (values.length != 8) {
                throw new IllegalStateException("官方 dong虾目录第 " + (index + 1) + " 行无效");
            }
            result.add(new AssistantSpec(
                    values[0], values[1], values[2], values[3], values[4], values[5],
                    Integer.parseInt(values[6]), List.of(values[7].split("\\|"))));
        }
        return List.copyOf(result);
    }

    private Path requiredDirectory(String name) {
        final Path path = Path.of(requiredEnvironment(name)).toAbsolutePath().normalize();
        if (!Files.isDirectory(path)) {
            throw new IllegalStateException("目录不存在：" + path);
        }
        return path;
    }

    private Path requiredFile(Path path) {
        final Path normalized = path.toAbsolutePath().normalize();
        if (!Files.isRegularFile(normalized)) {
            throw new IllegalStateException("文件不存在：" + normalized);
        }
        return normalized;
    }

    private String requiredEnvironment(String name) {
        final String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("缺少官方 dong虾导入输入：" + name);
        }
        return value.strip();
    }

    private record AssistantSpec(
            String slug,
            String code,
            String name,
            String avatar,
            String sceneCode,
            String billingRuleKey,
            int sortOrder,
            List<String> skillDirectories) {
    }

    private static final class PathMultipartFile implements MultipartFile {

        private final String fieldName;
        private final String originalFilename;
        private final String contentType;
        private final byte[] content;

        private PathMultipartFile(
                String fieldName, String originalFilename,
                String contentType, byte[] content) {
            this.fieldName = fieldName;
            this.originalFilename = originalFilename;
            this.contentType = contentType;
            this.content = content.clone();
        }

        static PathMultipartFile skill(Path path) throws IOException {
            return new PathMultipartFile(
                    "skillFiles", "SKILL.md", "text/markdown",
                    Files.readAllBytes(requiredRegularFile(path)));
        }

        static PathMultipartFile avatar(Path path) throws IOException {
            final Path file = requiredRegularFile(path);
            final String contentType = file.getFileName().toString().toLowerCase().endsWith(".png")
                    ? "image/png" : "image/jpeg";
            return new PathMultipartFile(
                    "avatar", file.getFileName().toString(), contentType,
                    Files.readAllBytes(file));
        }

        private static Path requiredRegularFile(Path path) {
            final Path normalized = path.toAbsolutePath().normalize();
            if (!Files.isRegularFile(normalized)) {
                throw new IllegalStateException("导入文件不存在：" + normalized);
            }
            return normalized;
        }

        @Override
        public String getName() {
            return fieldName;
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return content.length == 0;
        }

        @Override
        public long getSize() {
            return content.length;
        }

        @Override
        public byte[] getBytes() {
            return content.clone();
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(content);
        }

        @Override
        public void transferTo(File destination) throws IOException {
            Files.write(destination.toPath(), content);
        }
    }
}
