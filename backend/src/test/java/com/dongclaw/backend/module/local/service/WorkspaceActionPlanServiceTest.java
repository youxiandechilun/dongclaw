package com.dongclaw.backend.module.local.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.local.model.ClientLocalActions;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkspaceActionPlanServiceTest {

    private final WorkspaceActionPlanService service =
            new WorkspaceActionPlanService(new ObjectMapper());

    @Test
    void shouldOnlyRequestProtocolForExplicitLocalOperations() {
        assertThat(service.requested("帮我调研目前国内中转站现状")).isFalse();
        assertThat(service.requested("请读取 U 盘工作区里的报告.txt")).isTrue();
        assertThat(service.requested("查看 E:\\同于野\\账号凭证 里的文件")).isTrue();
    }

    @Test
    void shouldParseSupportedActionsAndNormalizePaths() {
        final ClientLocalActions.Plan plan = service.parse("""
                {
                  "reply": "本地动作完成后回复",
                  "actions": [
                    {"type":"LIST_DIRECTORY","path":"E:\\\\同于野\\\\账号凭证"},
                    {"type":"READ_TEXT","path":"桌面/说明.txt"},
                    {"type":"SEARCH_TEXT","path":"文档","pattern":"关键字"}
                  ]
                }
                """);

        assertThat(plan.reply()).isEqualTo("本地动作完成后回复");
        assertThat(plan.actions()).satisfiesExactly(
                action -> {
                    assertThat(action.type()).isEqualTo(ClientLocalActions.Type.LIST_DIRECTORY);
                    assertThat(action.path()).isEqualTo("E:\\同于野\\账号凭证");
                    assertThat(action.arguments()).isEmpty();
                },
                action -> {
                    assertThat(action.type()).isEqualTo(ClientLocalActions.Type.READ_TEXT);
                    assertThat(action.path()).isEqualTo("桌面/说明.txt");
                },
                action -> {
                    assertThat(action.type()).isEqualTo(ClientLocalActions.Type.SEARCH_TEXT);
                    assertThat(action.path()).isEqualTo("文档");
                    assertThat(action.pattern()).isEqualTo("关键字");
                });
    }

    @Test
    void shouldAllowPureConversationAndMarkdownJsonFence() {
        assertThat(service.parse("""
                ```json
                {"reply":"不需要访问本地工作区","actions":[]}
                ```
                """)).satisfies(plan -> {
                    assertThat(plan.reply()).isEqualTo("不需要访问本地工作区");
                    assertThat(plan.actions()).isEmpty();
                });
    }

    @Test
    void shouldAcceptArtifactCreationAndRejectUnsupportedArtifactPaths() {
        final ClientLocalActions.Plan plan = service.parse("""
                {"reply":"已创建真实文件","actions":[{
                  "type":"CREATE_ARTIFACT","path":"工作周报.docx",
                  "content":"# 工作周报\\n\\n本周完成事项","arguments":[]
                }]}
                """);

        assertThat(plan.actions()).singleElement().satisfies(action -> {
            assertThat(action.type()).isEqualTo(ClientLocalActions.Type.CREATE_ARTIFACT);
            assertThat(action.path()).isEqualTo("工作周报.docx");
            assertThat(action.content()).contains("本周完成事项");
        });
        assertInvalid("""
                {"reply":"完成","actions":[{
                  "type":"CREATE_ARTIFACT","path":"docs/工作周报.docx","content":"内容"
                }]}
                """);
        assertInvalid("""
                {"reply":"完成","actions":[{
                  "type":"CREATE_ARTIFACT","path":"工作周报.exe","content":"内容"
                }]}
                """);
    }

    @Test
    void shouldAcceptAbsoluteAndCommonDirectoryPaths() {
        assertThat(service.parse(planWithRead("C:\\Windows\\system.ini")).actions())
                .singleElement().extracting(ClientLocalActions.Planned::path)
                .isEqualTo("C:\\Windows\\system.ini");
        assertThat(service.parse(planWithRead("桌面/资料.txt")).actions()).hasSize(1);
        assertThat(service.parse(planWithRead("\\\\server\\share\\secret.txt")).actions())
                .hasSize(1);
    }

    @Test
    void shouldRejectRelativePathsAndMutatingActions() {
        assertInvalid(planWithRead("/etc/passwd"));
        assertInvalid(planWithRead("../secret.txt"));
        assertInvalid(planWithRead("普通相对路径.txt"));
        assertInvalid("{\"reply\":\"完成\",\"actions\":[{\"type\":\"WRITE_TEXT\","
                + "\"path\":\"C:\\\\Temp\\\\x.txt\",\"content\":\"修改\"}]}");
        assertInvalid("{\"reply\":\"完成\",\"actions\":[{\"type\":\"RUN_PYTHON\","
                + "\"path\":\"C:\\\\Temp\\\\x.py\"}]}");
    }

    @Test
    void shouldRejectTooManyActionsAndOversizedContent() {
        final String actions = IntStream.range(0, 21)
                .mapToObj(index -> "{\"type\":\"READ_TEXT\",\"path\":\"file-"
                        + index + ".txt\"}")
                .reduce((left, right) -> left + "," + right).orElseThrow();
        assertInvalid("{\"reply\":\"完成\",\"actions\":[" + actions + "]}");
        assertInvalid("{\"reply\":\"完成\",\"actions\":[{\"type\":\"CREATE_ARTIFACT\"," 
                + "\"path\":\"large.txt\",\"content\":\""
                + "x".repeat(2 * 1024 * 1024 + 1) + "\"}]}");
    }

    @Test
    void shouldRejectMalformedProviderResponse() {
        assertInvalid("不是 JSON");
        assertInvalid("{\"reply\":\"完成\",\"actions\":[{\"type\":\"UNKNOWN\"}]}");
        assertInvalid("{\"reply\":\"完成\"}");
    }

    private String planWithRead(String path) {
        try {
            return new ObjectMapper().writeValueAsString(new ClientLocalActions.Plan(
                    "完成", java.util.List.of(new ClientLocalActions.Planned(
                    ClientLocalActions.Type.READ_TEXT, path, null, null,
                    java.util.List.of()))));
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new AssertionError(exception);
        }
    }

    private void assertInvalid(String value) {
        assertThatThrownBy(() -> service.parse(value))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.code())
                                .isEqualTo(BusinessCode.AI_PROVIDER_RESPONSE_INVALID));
    }
}
