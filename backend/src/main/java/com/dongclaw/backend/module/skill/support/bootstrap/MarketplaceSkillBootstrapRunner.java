package com.dongclaw.backend.module.skill.support.bootstrap;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.assistant.mapper.OfficialAssistantMapper;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.skill.model.request.admin.SkillCategoryCreateRequest;
import com.dongclaw.backend.module.skill.service.admin.SkillAdminService;
import com.dongclaw.backend.module.skill.service.admin.SkillMarkdownImportService;
import com.dongclaw.backend.module.skill.support.InMemoryMultipartFile;
import com.dongclaw.backend.module.skill.support.SkillMarkdownParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class MarketplaceSkillBootstrapRunner implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            MarketplaceSkillBootstrapRunner.class);
    private static final String COMMAND_OPTION = "dongclaw.command";
    private static final String COMMAND = "configure-marketplace-skills";
    private static final String IP_ADDRESS = "127.0.0.1";
    private static final PageQuery PAGE = new PageQuery(
            1, 100, "updatedAt", SortDirection.DESC);
    private static final List<SkillGroup> GROUPS = List.of(
            new SkillGroup("dong-wenwen", "文档办公", "DOCUMENT", 10,
                    "01-dong文文-Word文档.png"),
            new SkillGroup("dong-biaobiao", "表格数据", "SPREADSHEET", 20,
                    "02-dong表表-Excel数据.png"),
            new SkillGroup("dong-caicai", "财务会计", "FINANCE", 30,
                    "03-dong财财-会计财务.png"),
            new SkillGroup("dong-mama", "编程自动化", "CODE", 40,
                    "04-dong码码-编程自动化.png"),
            new SkillGroup("dong-yanyan", "演示汇报", "PRESENTATION", 50,
                    "05-dong演演-PPT汇报.png"),
            new SkillGroup("dong-yanyan-research", "研究分析", "RESEARCH", 60,
                    "06-dong研研-资料研究.png"),
            new SkillGroup("dong-cece", "项目策划", "PLANNING", 70,
                    "07-dong策策-项目策划.png"),
            new SkillGroup("dong-youyou", "沟通协作", "COMMUNICATION", 80,
                    "08-dong邮邮-邮件日程.png"),
            new SkillGroup("dong-yiyi", "翻译语言", "TRANSLATION", 90,
                    "09-dong译译-翻译润色.png"),
            new SkillGroup("dong-chuangchuang", "视觉创意", "CREATIVE", 100,
                    "10-dong创创-视觉创意.png"));

    private final AdminAccountMapper adminAccountMapper;
    private final OfficialAssistantMapper officialAssistantMapper;
    private final SkillAdminService skillAdminService;
    private final SkillMarkdownImportService importService;
    private final SkillMarkdownParser parser;

    public MarketplaceSkillBootstrapRunner(
            AdminAccountMapper adminAccountMapper,
            OfficialAssistantMapper officialAssistantMapper,
            SkillAdminService skillAdminService,
            SkillMarkdownImportService importService,
            SkillMarkdownParser parser) {
        this.adminAccountMapper = adminAccountMapper;
        this.officialAssistantMapper = officialAssistantMapper;
        this.skillAdminService = skillAdminService;
        this.importService = importService;
        this.parser = parser;
    }

    @Override
    public void run(ApplicationArguments arguments) throws Exception {
        if (!isCommand(arguments)) return;
        final Path assets = requiredDirectory("DONGCLAW_ASSETS_ROOT");
        final AdminPrincipal principal = principal(
                requiredEnvironment("DONGCLAW_ADMIN_USERNAME"));
        final Set<String> existingNames = new HashSet<>();
        skillAdminService.page(PAGE).items().forEach(item -> existingNames.add(item.name()));
        final Set<String> officialAssistantNames =
                new HashSet<>(officialAssistantMapper.listAllVersionNames());
        int imported = 0;
        int skipped = 0;
        for (SkillGroup group : GROUPS) {
            final String categoryId = ensureCategory(group, principal);
            final byte[] icon = Files.readAllBytes(requiredFile(assets.resolve(group.icon())));
            for (Path skillPath : skillFiles(assets, group.slug())) {
                final byte[] markdown = Files.readAllBytes(skillPath);
                final var skillFile = new InMemoryMultipartFile(
                        "skillFile", "SKILL.md", "text/markdown", markdown);
                final String name = parser.parse(skillFile).name();
                if (officialAssistantNames.contains(name)) {
                    skipped++;
                    LOGGER.info("跳过官方 dong虾 同名内置 Skill name={}", name);
                    continue;
                }
                if (!existingNames.add(name)) {
                    skipped++;
                    continue;
                }
                importService.importAndPublish(
                        categoryId, skillFile,
                        new InMemoryMultipartFile("icon", group.icon(), "image/png", icon),
                        principal, IP_ADDRESS);
                imported++;
                LOGGER.info("Skill 大厅发布完成 category={} name={}", group.label(), name);
            }
        }
        LOGGER.info("Skill 大厅初始化完成 imported={} skipped={} total={}",
                imported, skipped, imported + skipped);
    }

    private String ensureCategory(SkillGroup group, AdminPrincipal principal) {
        return skillAdminService.categories().stream()
                .filter(item -> group.label().equals(item.label()))
                .findFirst()
                .map(item -> item.categoryId())
                .orElseGet(() -> skillAdminService.createCategory(
                        new SkillCategoryCreateRequest(
                                "OFFICIAL_" + group.categoryKey(), group.label(), group.sortOrder()),
                        principal, IP_ADDRESS).categoryId());
    }

    private List<Path> skillFiles(Path assets, String slug) throws IOException {
        final Path root = requiredDirectory(assets.resolve("official-skills").resolve(slug));
        final List<Path> result = new ArrayList<>();
        try (var children = Files.list(root)) {
            for (Path child : children.sorted().toList()) {
                final Path skill = child.resolve("SKILL.md");
                if (Files.isRegularFile(skill)) result.add(skill);
            }
        }
        if (result.isEmpty()) throw new IllegalStateException("Skill 目录为空：" + root);
        return List.copyOf(result);
    }

    private boolean isCommand(ApplicationArguments arguments) {
        final List<String> values = arguments.getOptionValues(COMMAND_OPTION);
        return values != null && values.contains(COMMAND);
    }

    private AdminPrincipal principal(String username) {
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        if (account == null || account.status() != AdminStatus.ACTIVE) {
            throw new IllegalStateException("Skill 导入要求有效管理员：" + username);
        }
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "local-marketplace-skill-bootstrap", OffsetDateTime.now().plusHours(1));
    }

    private Path requiredDirectory(String environmentName) {
        return requiredDirectory(Path.of(requiredEnvironment(environmentName)));
    }

    private Path requiredDirectory(Path path) {
        final Path normalized = path.toAbsolutePath().normalize();
        if (!Files.isDirectory(normalized)) {
            throw new IllegalStateException("目录不存在：" + normalized);
        }
        return normalized;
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
            throw new IllegalStateException("缺少 Skill 初始化输入：" + name);
        }
        return value.strip();
    }

    private record SkillGroup(
            String slug,
            String label,
            String categoryKey,
            int sortOrder,
            String icon) {
    }
}
