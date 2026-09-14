package com.dongclaw.backend.module.skill.service.runtime;

import com.dongclaw.backend.module.assistant.model.runtime.AssistantExecutionProfile;
import com.dongclaw.backend.module.skill.mapper.SkillExecutionContextMapper;
import com.dongclaw.backend.module.skill.model.command.SkillExecutionContextCreation;
import com.dongclaw.backend.module.skill.model.runtime.SkillExecutionRecords;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SkillExecutionContextServiceTest {

    @Test
    void shouldSnapshotAndCombineMultipleSkillInstructions() {
        final SkillExecutionContextMapper mapper = mock(SkillExecutionContextMapper.class);
        final SkillExecutionContextService service = new SkillExecutionContextService(mapper);
        final AssistantExecutionProfile assistant = new AssistantExecutionProfile(
                AssistantExecutionProfile.AssistantKind.CUSTOM,
                null, 7L, 11L, "CUSTOM_TEST", "assistant-public-id",
                "dong测试", "/avatar", "你好", "基础角色指令",
                "GENERAL", "STANDARD");
        when(mapper.listEnabledPackages(
                5L, "CUSTOM", "assistant-public-id")).thenReturn(List.of(
                new SkillExecutionRecords.Package(
                        21L, 31L, "表格处理", "1.0.0", skillPackage("读取并整理表格。")),
                new SkillExecutionRecords.Package(
                        22L, 32L, "文档审阅", "2.0.0", skillPackage("检查文档风险。"))));
        when(mapper.insert(any(SkillExecutionContextCreation.class))).thenReturn(1);

        service.snapshot(9L, 5L, assistant);

        final ArgumentCaptor<SkillExecutionContextCreation> captor =
                ArgumentCaptor.forClass(SkillExecutionContextCreation.class);
        verify(mapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(SkillExecutionContextCreation::instruction)
                .containsExactly("读取并整理表格。", "检查文档风险。");
        assertThat(captor.getAllValues())
                .extracting(SkillExecutionContextCreation::sortOrder)
                .containsExactly(0, 1);

        when(mapper.listTaskInstructions(9L)).thenReturn(List.of(
                new SkillExecutionRecords.Instruction("表格处理", "1.0.0", "读取并整理表格。"),
                new SkillExecutionRecords.Instruction("文档审阅", "2.0.0", "检查文档风险。")));
        assertThat(service.appendTo(9L, "基础角色指令"))
                .contains("基础角色指令", "name=\"表格处理\"", "读取并整理表格。",
                        "name=\"文档审阅\"", "检查文档风险。");
    }

    @Test
    void shouldNotLoadMarketplaceSkillsForOfficialAssistant() {
        final SkillExecutionContextMapper mapper = mock(SkillExecutionContextMapper.class);
        final SkillExecutionContextService service = new SkillExecutionContextService(mapper);
        final AssistantExecutionProfile assistant = new AssistantExecutionProfile(
                AssistantExecutionProfile.AssistantKind.OFFICIAL,
                7L, null, 11L, "OFFICIAL_TEST", "assistant-public-id",
                "dong官方", "/avatar", "你好", "官方内置角色指令",
                "GENERAL", "STANDARD");

        service.snapshot(9L, 5L, assistant);

        verifyNoInteractions(mapper);
    }

    private byte[] skillPackage(String instruction) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("SKILL.md"));
            zip.write(("---\nname: 测试 Skill\n---\n" + instruction)
                    .getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.finish();
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("测试 Skill 包构造失败", exception);
        }
    }
}
