# U 盘便携工具说明

## 1. 交付目录

Windows 便携版部署到 U 盘后使用以下结构：

```text
H:\dongclaw\
├─ dongclaw-0.1.0-windows-portable.exe
├─ license.key
├─ delivery-manifest.json
├─ tools-manifest.json
├─ 工具说明.md
├─ tools\
│  ├─ tool-probes.json
│  ├─ python\
│  ├─ rg\
│  ├─ ffmpeg\
│  └─ artifact\
└─ dongclaw-data\
   ├─ app-state\
   ├─ materials\
   ├─ results\
   ├─ temp\
   └─ workspaces\
```

盘符可能变化，客户端不把 `H:` 写入配置。工具目录始终相对于 Portable EXE 所在目录解析。

## 2. 已交付工具

| 工具或组件 | 固定版本 | 用途 |
|---|---:|---|
| Python Embeddable | 3.12.10 | 本地脚本与办公自动化运行时 |
| ripgrep | 14.1.1 | 工作区全文搜索 |
| FFmpeg / FFprobe | n8.1.2-44-g7c533d0f86 | 长视频剪辑、转码、配乐与媒体探测 |
| openpyxl | 3.1.5 | Excel 工作簿读取与写入 |
| python-docx | 1.2.0 | Word 文档读取与写入 |
| python-pptx | 1.0.2 | PowerPoint 演示文稿生成 |
| reportlab | 4.4.4 | 中文 PDF 文档生成 |
| pypdf | 6.16.1 | PDF 合并、拆分、文本提取与元数据处理 |
| Pillow | 12.3.0 | 图片读取、转换与基础处理 |
| create_artifact.py | 随客户端版本 | 统一生成 DOCX、PDF、XLSX 和 PPTX 成果 |

上述 Python 组件及其必要依赖已经放入 `tools\python\Lib\site-packages`，用户不需要自行安装 Python、pip 或这些依赖。

## 3. 完整性与启动自检

部署脚本对 EXE 和工具目录分别计算 SHA-256。`tools-manifest.json` 保存每个工具文件的相对路径、大小和 SHA-256。

客户端启动自检会执行：

1. 首先校验 U 盘根目录的 `license.key`，确认格式、校验和及卷指纹一致。
2. 校验 EXE 解包资源完整性。
3. 校验 U 盘 `tools` 目录全部文件摘要。
4. 执行 `python.exe --version`。
5. 执行 `rg.exe --version`。
6. 使用隔离模式导入 `openpyxl`、`docx`、`pptx`、`reportlab`、`pypdf` 和 `PIL`，并确认成果生成器脚本存在。
7. 分别执行 U 盘内的 `ffmpeg.exe -version` 和 `ffprobe.exe -version`，确认剪辑与媒体探测组件可用。
8. 真实检查 `dongclaw-data\results` 成果目录及本地 JSON 索引可写。
9. 检查工作区可写性和 U 盘剩余空间。

成果采用 `年\月\日\dong虾名称\成果类型` 分类保存，索引文件位于 `dongclaw-data\results\.results-index.json`。该索引不是独立数据库服务，不需要用户安装数据库，只记录成果来源、文件路径、时间和类型，便于成果页查询与重启恢复。

启动页、个人设置和系统设置复用同一套自检流程。自检不检查账号会话，也不把 U 盘授权与用户账号绑定。

`tools\tool-probes.json` 是打包、部署、交付验收和客户端自检共同使用的唯一工具探针注册表。任一必要工具丢失、被修改、版本输出不符合要求或无法运行时，自检返回失败，不把缺失工具静默当作可用。

## 4. 扩展原则

后续可以增加更多便携工具，但必须同时满足：

- 来源可验证并固定版本。
- 许可证允许随产品分发。
- 下载或安装过程有摘要校验。
- 工具必须放在 Portable EXE 同级的 `tools` 目录，不调用用户电脑自行安装的同名程序。
- 工具必须登记到 `tools\tool-probes.json`，至少提供版本命令或最小功能探针。
- 新增的工具一级目录如果没有探针登记，准备工具、打包、部署、交付验收和客户端自检均直接失败。
- 工具的全部交付文件必须写入 `tools-manifest.json`，逐文件记录大小和 SHA-256。
- 客户端真实使用该工具，或明确说明它只供用户手工使用。

不把来源不明的 EXE、破解软件、需要管理员权限的安装包或用途不明确的大型桌面软件直接放入交付目录。
