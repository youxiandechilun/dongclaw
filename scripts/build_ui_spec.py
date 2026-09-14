# -*- coding: utf-8 -*-
"""Build the full dongclaw client UI prompt spec (style locked to A03 sand + sage)."""
import io
import json
import os

STYLE = (
    "Light theme pairing warm sand-beige surfaces (#FCFAF7 main canvas, #FEFDFC cards, "
    "#F6F5F0 secondary panels, #E0DFDB warm hairline borders) with a muted sage green "
    "primary accent (#5C8A6E) and a soft clay-terracotta secondary accent (#D98A6A). "
    "Warm charcoal text (#2E2A26) instead of pure black, warm gray secondary text (#8A837B). "
    "Earthy, calm and organic. Rounded 14-16px cards, no harsh lines, panels separated by "
    "gentle tonal shifts rather than heavy borders. Very subtle warm shadows."
)

HEADER = (
    "A high-fidelity desktop application UI design mockup, full 16:10 window screenshot, "
    "clean flat vector design comp, straight-on view, filling the entire canvas edge to edge. "
    "No browser chrome, no phone, no 3D perspective, no annotation labels, no watermark, "
    "no design-tool panels or rulers, no callout arrows.\n\n"
    "PRODUCT: \"dongclaw\" - a professional AI office workspace for Windows that runs from a "
    "USB drive. Its mascots are a family of ten cute little cartoon shrimp office assistants."
)

CHARACTER = (
    "CHARACTER ART: assistant avatars are tiny charming cartoon shrimp characters in warm "
    "terracotta-coral tones with simple soft shading, each holding a small office prop hinting "
    "at its job. They stay small and contained inside circular frames. The interface itself "
    "remains a serious professional tool, only lightly warmed by these characters."
)

TYPO = (
    "TYPOGRAPHY: mixed Simplified Chinese with a little English, clean modern sans-serif, "
    "correctly spelled and crisply legible at realistic small UI sizes, high information "
    "density like a real professional tool."
)

FOOTER = (
    "OVERALL FEELING: gently warm, soft and a little playful, but restrained and credible for "
    "daily professional office work. Approachable, never childish, never toy-like, never a game "
    "UI. Consistent modest corner radii, calm elevation, strict grid alignment.\n\n"
    "IMPORTANT PRODUCT RULES THAT MUST BE VISIBLE IN THE DESIGN: never show any AI model names, "
    "model pickers or token counts anywhere - users pick a shrimp assistant, never a model. "
    "User currency is always called \"积分\". All user files live on the USB drive.\n\n"
    "VISUAL STYLE: " + STYLE
)

# The persistent three-region shell, reused by every in-app page.
SHELL = (
    "PERSISTENT APP SHELL, always drawn identically on every in-app screen:\n"
    "- Far left, a 64px icon-only function rail: small shrimp logo at top; three monoline main "
    "icons (workspace/chat, results folder, Skill hall grid); a flexible gap; then three bottom "
    "items - a tiny USB glyph with a small green dot, a small coin glyph with \"1,280\" in tiny "
    "text, and a round user avatar at the very bottom. No text labels in this rail.\n"
    "- Immediately right, a 280px assistant panel on a slightly different tone: a top action row "
    "with a small square plus icon button on the left and a rounded search field reading "
    "\"搜索dong虾或会话\"; then a two-level tree with small group headers \"进行中\", \"最近会话\", "
    "\"官方dong虾\" (ten rows: dong文文, dong表表, dong财财, dong码码, dong演演, dong研研, dong策策, "
    "dong邮邮, dong译译, dong创创) and \"我的dong虾\" (two custom rows, one tagged \"未安装Skill\"). "
    "Each assistant row is a circular shrimp avatar plus bold Chinese name plus a small gray "
    "one-line role description.\n"
)

PAGES = []


def page(pid, title, body, shell=True, note=""):
    PAGES.append({"id": pid, "title": title, "body": body, "shell": shell, "note": note})


# ---------------------------------------------------------------- 00 启动与授权
page(
    "00-01-启动自检",
    "启动自检",
    "A small centered startup window on a neutral desktop backdrop, about 520x560, not the full "
    "three-column app. Top shows the dongclaw shrimp logo and the product name \"dongclaw · dong虾\". "
    "Below it a vertical checklist of self-check items, each a row with a status glyph and Chinese "
    "label: \"U盘授权\" done, \"工作区可读写\" done, \"剩余空间 86GB\" done, "
    "\"客户端组件\" done, \"U盘工具完整性\" done, \"网络与服务状态\" currently spinning. "
    "Capability chips below read \"文档处理可用\", \"图片识别可用\", \"表格处理可用\". A small collapsed "
    "row at the bottom reads \"查看详细诊断\" with a chevron. A thin progress bar and a text button "
    "\"取消\".",
    shell=False,
)
page(
    "00-02-启动自检失败",
    "启动自检失败",
    "The same centered startup window, but in an error state. The item \"U盘硬件与授权\" shows a clay-red "
    "error glyph with the message \"未检测到指定dong虾U盘\". An expanded explanation card below gives a "
    "short cause line and three suggested actions as bullet rows. Two buttons: a filled \"重新检测\" and "
    "a text \"退出\". A small link reads \"复制诊断信息\". Remaining checklist rows are dimmed as not run.",
    shell=False,
)
page(
    "00-03-U盘未插入引导",
    "U盘未插入引导",
    "A centered window with a friendly medium-sized illustration of a cartoon shrimp holding a USB "
    "drive, slightly larger than an avatar but still restrained. Headline \"请插入你的dong虾U盘\". A short "
    "gray paragraph explains the client runs from the USB drive and that sessions and results are "
    "stored there. A filled sage button \"我已插入，重新检测\" and a text link \"了解dong虾U盘\".",
    shell=False,
)

# ---------------------------------------------------------------- 01 登录注册
page(
    "01-01-登录-手机号",
    "登录 手机号验证码",
    "A centered login window about 900x620 split into two halves. The left half is a warm sand panel "
    "with the dongclaw logo, the tagline \"你的U盘随身AI办公台\", and a tidy row of several small circular "
    "shrimp avatars as decoration. The right half is a white form: title \"登录 dongclaw\", two tabs "
    "\"手机号登录\" (active) and \"微信扫码\", a phone number input with a \"+86\" prefix, a verification "
    "code input with a right-side text button \"获取验证码\", a checkbox row reading \"我已阅读并同意《用户协议》"
    "和《隐私政策》\" where the two document names are sage-colored links, a full-width filled sage "
    "\"登录 / 注册\" button, and a small gray note \"未注册的手机号将自动创建账号\". At the bottom of the "
    "window a small muted outlined button reads \"开发模式：跳过登录\".",
    shell=False,
)
page(
    "01-02-登录-验证码倒计时",
    "登录 验证码已发送",
    "The same login window, right half in the code-sent state: the phone input is filled with a masked "
    "number, the code input shows a 6-box segmented code entry with 4 boxes filled, the right side text "
    "reads \"58s后重发\" in gray, and a small helper line reads \"验证码已发送至 138****6021\". A small text "
    "link below reads \"收不到验证码？\". Keep the \"开发模式：跳过登录\" button.",
    shell=False,
)
page(
    "01-03-登录-微信扫码",
    "登录 微信扫码",
    "The same login window with the \"微信扫码\" tab active. The right half centers a large QR code inside "
    "a rounded frame with a tiny WeChat-style glyph badge in the middle, the caption \"请使用微信扫一扫登录\", "
    "a small gray line \"二维码 2分钟内有效\", and a text link \"刷新二维码\". The agreement checkbox row stays "
    "visible below. Keep the \"开发模式：跳过登录\" button.",
    shell=False,
)
page(
    "01-04-登录-扫码已确认",
    "登录 扫码状态",
    "The same WeChat login panel but the QR code area is replaced by a success state: a soft sage check "
    "circle, a masked nickname line \"微信用户 张**\", the text \"扫码成功，正在登录\", and a small spinner. A "
    "text link reads \"使用其他账号\".",
    shell=False,
)
page(
    "01-05-注册-补充资料",
    "注册 首次补充资料",
    "A centered onboarding window. Title \"完善你的账号\", subtitle \"仅用于客户端显示\". A form with a nickname "
    "input, and an avatar picker showing a grid of 8 preset circular avatars where several are cute "
    "shrimp illustrations and others are simple abstract shapes, one currently selected with a sage ring, "
    "plus a last tile with a plus icon labeled \"上传\". A small gray note reads \"头像来自平台头像库，可稍后修改\". "
    "Buttons \"跳过\" and filled \"完成\".",
    shell=False,
)
page(
    "01-06-用户协议",
    "用户协议全文",
    "A centered document modal about 820x680 over a dimmed login background. Header shows the title "
    "\"用户协议\" with a small version line \"版本 v1.2 · 生效日期 2026-08-01\" and a close icon. The body is a "
    "long scrollable rich text document with numbered Chinese section headings and dense small paragraph "
    "text, a visible scrollbar partway down. A pinned footer bar contains a checkbox \"我已阅读并同意本协议\" "
    "(disabled-looking until scrolled) and buttons \"不同意\" and a filled \"同意并继续\".",
    shell=False,
)
page(
    "01-07-隐私政策要点",
    "隐私政策与数据说明",
    "A centered modal titled \"隐私与数据说明\". The body is organized as four labeled cards with small icons: "
    "\"只存U盘\" explaining sessions, attachments and results stay on the USB drive; \"云端保存什么\" listing "
    "account, points and order metadata; \"模型处理\" explaining that using cloud models means necessary "
    "content reaches the model provider; \"手机渠道\" explaining messages pass through the chat platform's own "
    "servers. Each card has two or three short gray lines. Footer has a link \"查看完整隐私政策\" and a filled "
    "\"我知道了\".",
    shell=False,
)
page(
    "01-08-授权绑定U盘",
    "U盘授权绑定",
    "A centered window titled \"绑定当前dong虾U盘\". Shows a device card with a USB glyph, a masked device serial "
    "\"SN: DC-****-7A21\", capacity \"128GB\", and a sage \"已通过校验\" chip. Below, a short explanation that the "
    "authorization binds to this drive and that sessions and results will be stored on it. A warning tinted "
    "row notes that if the drive is lost the account and points can be recovered but local files cannot. "
    "Buttons \"稍后\" and filled \"确认绑定\".",
    shell=False,
)
page(
    "01-09-U盘授权冲突",
    "U盘授权冲突",
    "A centered window in a warning state titled \"该账号已绑定其他U盘\". Two device cards side by side, the left "
    "labeled \"当前U盘\" and the right labeled \"已绑定U盘\" with masked serials and last-used dates. Explanatory "
    "text about freezing the old authorization. A clay-tinted notice that the old drive will stop working. "
    "Buttons \"取消\" and a filled clay \"冻结旧U盘并绑定当前U盘\".",
    shell=False,
)

# ---------------------------------------------------------------- 02 工作台
page(
    "02-01-工作台-会话进行中",
    "工作台 会话工作室",
    "The main three-column workspace. In the assistant tree, \"dong码码\" in the 官方dong虾 group is expanded and "
    "selected with a soft sage pill, revealing three indented session rows with small timestamps, one "
    "highlighted as active; the 进行中 group at top shows a spinner row \"生成季度报表\" with a small count badge "
    "\"2\". Center column: a top bar with dong码码's avatar, name, gray subtitle \"编程与自动化\" and the session "
    "name; a chat thread with a short right-aligned user bubble, then a wide left-aligned assistant reply "
    "containing a three-item task checklist (two check marks, one spinner) and a result file card with a "
    "document icon, filename and a \"下载\" link; at the bottom a large rounded composer with placeholder text, "
    "paperclip icon, plus icon and a filled circular sage send button. Right column 300px: section \"本次任务\" "
    "with three labeled rows, section \"会话资料\" with two file thumbnail chips, and a bottom status strip "
    "\"U盘已连接 · 可安全退出\" with a small green dot.",
)
page(
    "02-02-工作台-空会话",
    "工作台 新会话空状态",
    "The same shell, but the center column is an empty new session: a medium-sized friendly illustration of "
    "the dong文文 shrimp holding a document, the greeting \"我是dong文文，帮你处理文档\", and below it four suggested "
    "task cards in a 2x2 grid with short Chinese labels like \"写一份季度总结报告\", \"整理这份合同初稿\", \"校对并统一格式\", "
    "\"生成文档目录结构\". The composer sits at the bottom. The right column shows an empty-state hint that "
    "materials will appear here. In the tree, dong文文 is selected and expanded with one child row \"新会话\".",
)
page(
    "02-04-工作台-任务失败",
    "任务失败与重试",
    "The same workspace where the assistant reply shows a failure state: a clay-tinted inline result card with "
    "an error glyph, the message \"任务执行失败\", a short reason line, a gray line \"已释放预留积分 120\", and two small "
    "buttons \"重试\" and \"查看详情\". The 进行中 group row in the tree shows a clay dot instead of a spinner.",
)
page(
    "02-05-工作台-资料上传",
    "会话资料上传",
    "The same workspace with a drag-and-drop overlay across the center column: a dashed rounded sage border, a "
    "centered upload glyph and the text \"拖放文件到当前会话\", with a small gray line \"支持 Word、Excel、PPT、PDF、图片\". "
    "Behind it the right column 会话资料 section lists three file rows with type icons, file sizes and small "
    "remove icons, one row showing a thin progress bar at 60 percent.",
)
page(
    "02-06-工作台-图片理解",
    "图片理解任务",
    "The same workspace where the user message contains an image thumbnail and the assistant reply shows a "
    "structured recognition result: a small preview of the source image on the left, and on the right a "
    "labeled list of extracted fields with values, plus a muted chip row reading \"识别到 3 处不确定项\" and a text "
    "link \"定向重新识别\". Below that a short natural-language analysis paragraph.",
)
page(
    "02-07-工作台-会话管理菜单",
    "会话右键菜单",
    "The same workspace with a small context menu opened over a session row in the tree, containing rows "
    "\"重命名\", \"置顶\", \"导出会话\", \"在文件夹中显示\", a divider, and a clay-colored \"删除会话\". Behind it a tiny "
    "inline rename input state is visible on another row.",
)
page(
    "02-08-工作台-离线态",
    "离线状态",
    "The same workspace in offline state: the Skill hall rail icon and the points item are desaturated and "
    "visibly disabled; the bottom status strip shows an amber dot with \"离线 · 仅可查看本地会话\"; the composer is "
    "disabled with the hint \"需要联网才能发送\"; a slim amber banner sits above the composer explaining local "
    "sessions and results remain viewable. The 进行中 group shows only historical rows with no spinner.",
)
page(
    "02-09-工作台-正在写入",
    "正在写入U盘",
    "The same workspace where the bottom status strip of the right column is in a warning treatment reading "
    "\"正在写入，请勿拔出\" with a small activity indicator, and the rail USB glyph shows an amber dot. A small "
    "toast in the lower right says the same thing with a thin progress bar.",
)
page(
    "02-10-工作台-搜索结果",
    "搜索命中结果",
    "The same shell where the assistant panel search field contains typed text \"报表\" and the tree below is "
    "replaced by grouped results: a small header \"dong虾\" with one matching assistant row, then a small header "
    "\"会话 · 4\" with four session rows, each prefixed by a tiny assistant avatar and a small gray assistant "
    "name so the owner is clear, with the matched keyword subtly highlighted in each session name.",
)
page(
    "02-11-工作台-安全退出",
    "安全退出确认",
    "The same workspace with a compact popover anchored to the rail's USB item, titled \"U盘状态\". It lists rows "
    "\"剩余空间 86GB / 128GB\" with a thin bar, \"待写入 0\", \"进行中任务 1\", and a sage line \"当前可以安全退出\". A "
    "warning line notes that one running task will be stopped. Buttons \"详细自检\" and a filled \"安全退出\".",
)

# ---------------------------------------------------------------- 03 成果
page(
    "03-01-成果-网格",
    "成果库 网格视图",
    "The results library replacing the center and right columns while the rail and assistant panel stay. Top "
    "bar has the title \"成果\", a search field, filter chips \"全部\", \"Word\", \"Excel\", \"PPT\", \"图片\", \"视频\", "
    "\"代码\", a sort dropdown \"最近生成\", and a grid/list toggle. Body is a responsive grid of result cards, each "
    "with a document or media thumbnail, a filename, a small row showing the owning assistant's tiny avatar "
    "and session name, a file size and a date. One video card shows a small play glyph and duration. Grouped "
    "under date headers \"今天\" and \"本周\".",
)
page(
    "03-02-成果-列表",
    "成果库 列表视图",
    "The same results area in dense list view: a table with columns 文件名, 类型, 来源dong虾, 会话, 大小, 生成时间, "
    "操作. Rows show type icons, tiny assistant avatars in the source column, and a hover row revealing small "
    "text actions \"预览\", \"打开位置\", \"另存为\". A checkbox column allows multi-select with a selection toolbar "
    "at the top showing \"已选择 3 项\" and actions.",
)
page(
    "03-03-成果-预览文档",
    "成果预览 文档",
    "A large preview panel: left side is a paginated document preview page rendering realistic Chinese report "
    "layout with headings and a table, with page thumbnails in a narrow strip. Right side is an info sidebar "
    "listing 文件名, 类型, 大小, 生成时间, 来源dong虾 with avatar, 来源会话, 消耗积分, and buttons \"另存为\", \"打开位置\", "
    "and a text link \"引用到当前会话\".",
)
page(
    "03-04-成果-跨会话引用确认",
    "跨会话引用确认",
    "A centered confirmation modal titled \"引用到当前会话\". It shows the source file card and an arrow to the "
    "target session card. A clearly worded amber notice explains that sessions are isolated by default and "
    "that this action will make the file readable by the target session. A checkbox \"不再提示\" and buttons "
    "\"取消\" and a filled \"确认引用\".",
)
page(
    "03-05-成果-删除确认",
    "成果删除确认",
    "A centered confirmation modal titled \"删除成果文件\", listing the file name and a clay-tinted warning that "
    "the file lives on the USB drive, deletion cannot be undone, and chat history will not be affected. "
    "Buttons \"取消\" and a filled clay \"删除\".",
)

# ---------------------------------------------------------------- 04 创建向导
page(
    "04-01-创建向导-开场",
    "AI创建向导 开场",
    "A wizard replacing the center area: a centered chat-style wizard card with a small header showing a "
    "4-step progress indicator (场景 / 角色 / 名称 / 头像) with step one active. The body is a friendly assistant "
    "message asking one question at a time: \"你想让这只dong虾帮你解决什么场景的问题？\" with three tappable example "
    "chips below. A composer at the bottom. On the right side a live summary card titled \"已确认信息\" is mostly "
    "empty with placeholder rows.",
)
page(
    "04-02-创建向导-角色访谈",
    "AI创建向导 角色访谈",
    "The same wizard at step two: the chat shows two completed question-answer exchanges above and a current "
    "question about the assistant's role and typical tasks. The right summary card now lists filled rows "
    "\"场景\", \"服务对象\", \"典型任务\" with short values and small edit pencils. Progress indicator shows step two "
    "active.",
)
page(
    "04-03-创建向导-命名校验",
    "AI创建向导 命名",
    "The wizard at step three: a name input pre-filled with \"dong小秘\" showing a sage valid check and a helper "
    "line \"名称需以 dong 开头\". Below it a small list of validation rows: \"以dong开头 通过\", \"长度合规 通过\", "
    "\"未与官方dong虾重名 通过\", \"未与你的其他dong虾重名 通过\". One example of an invalid attempt is shown as a "
    "dismissed clay chip reading \"小秘书 · 需以dong开头\".",
)
page(
    "04-04-创建向导-角色确认",
    "AI创建向导 角色定义确认",
    "The wizard at a summary step: a scrollable card showing generated content in labeled sections 角色定位, "
    "擅长任务, 不处理的任务, 语气与表达, 默认交付格式, 工作步骤偏好, each with a few short Chinese lines and a small "
    "edit pencil. A note reads that platform safety rules are always applied and not editable. Buttons "
    "\"继续聊天修改\" and a filled \"确认，生成头像\".",
)
page(
    "04-05-创建向导-头像候选",
    "AI创建向导 头像候选",
    "The wizard at step four: a 2x3 grid of six generated candidate shrimp avatars in circular frames, each "
    "clearly a different pose and prop variation, one selected with a sage ring and check badge. Below, a "
    "small row \"本次免费重新生成剩余 2 次\", an input to adjust the creative direction, and buttons \"重新生成\" and a "
    "filled \"使用该头像\". A small secondary tab reads \"从头像库选择\".",
)
page(
    "04-06-创建向导-完成",
    "AI创建向导 完成",
    "A success state card: the chosen avatar large in the center, the name \"dong小秘\", a one-line role summary, "
    "and a muted outlined tag \"尚未安装Skill\". A guidance card below explains that skills must be installed to "
    "extend capability, with a filled \"前往Skill大厅\" button and a text link \"先开始聊天\". In the tree behind, the "
    "new assistant now appears under 我的dong虾.",
)
page(
    "04-07-自定义dong虾-角色配置",
    "自定义dong虾 角色配置页",
    "A configuration page for a custom assistant: a header with the avatar, name \"dong小秘\", and tabs \"角色配置\", "
    "\"已安装Skill\", \"使用记录\". The 角色配置 tab is active showing an editable multi-line text area labeled \"角色指令\" "
    "containing several lines of Chinese instruction text, an \"示例对话\" section with two example pairs each "
    "editable and removable plus an \"添加示例\" dashed button, and a \"默认交付格式\" select. A locked gray card at the "
    "top reads \"平台安全与运行规则 · 不可编辑\" with a small lock icon. Footer has \"用AI向导修改\" and a filled \"保存\". A "
    "small amber hint notes that using the wizard later may overwrite manual edits.",
)
page(
    "04-08-自定义dong虾-已安装Skill",
    "自定义dong虾 已安装Skill",
    "The same configuration page on the \"已安装Skill\" tab: a list of four installed skill rows, each with a skill "
    "icon, name, version chip, a short capability line, a toggle switch for enable/disable, and a small overflow "
    "menu. One row shows an \"可更新 v1.3\" sage chip with an \"更新\" text button. One row shows a clay \"冲突\" chip "
    "with a short reason. A dashed \"从Skill大厅添加\" row sits at the bottom.",
)
page(
    "04-09-自定义dong虾-删除确认",
    "删除自定义dong虾",
    "A centered modal titled \"删除 dong小秘\" listing what will be removed and what will be kept: a clay warning that "
    "the assistant and its role config are deleted, and a gray note that existing sessions and generated results "
    "remain on the USB drive. A confirm input requiring the assistant name to be typed. Buttons \"取消\" and filled "
    "clay \"删除\".",
)

# ---------------------------------------------------------------- 05 Skill 大厅
page(
    "05-01-Skill大厅-首页",
    "Skill大厅 首页",
    "The Skill hall replacing the center and right area. A left inner category column lists 推荐, 办公文档, 表格与数据, "
    "研究与检索, 编程与自动化, 图片与视频, 翻译与语言, 效率与个人管理, a divider, then 已安装 and 可更新 with small count "
    "badges. Top has a search field and filter chips \"全部\", \"免费\", \"需积分\", \"兼容我的dong虾\". Body shows a "
    "featured horizontal banner card and then a responsive grid of skill cards, each with a rounded square skill "
    "icon, name, one-line description, a small publisher line \"官方\" with a tiny verified glyph, tag chips, and a "
    "small \"安装\" button. Two cards instead show a sage \"已安装\" state and one shows \"可更新\".",
)
page(
    "05-02-Skill详情",
    "Skill 详情",
    "A skill detail page: header with a large skill icon, name, version \"v1.2\", publisher \"官方\" with verified "
    "glyph, a signed-and-verified sage chip, and a prominent filled \"安装\" button. Body in two columns. Left: "
    "sections 功能说明, 适用场景, 典型示例 with two example cards, 更新说明 with a short changelog list. Right sidebar: "
    "labeled rows for 版本, 发布者, 支持输入 (chips), 支持输出 (chips), 预计积分范围, and a 所需权限 block listing rows with "
    "small icons - \"读取你选择的资料\", \"写入当前会话工作区\", \"执行本地代码\", \"访问网络\", each with an allow glyph, plus a "
    "依赖与冲突 row and a 安全状态 row.",
)
page(
    "05-03-Skill安装目标选择",
    "选择安装目标dong虾",
    "A centered modal over a dimmed skill detail, titled \"安装到哪只dong虾\". A short gray line explains skills can "
    "only be installed to custom assistants. A list shows only two custom assistant rows with checkboxes and "
    "avatars, one checked. A muted explanatory footnote reads \"官方dong虾使用系统内置Skill，不可安装\". Below, a compact "
    "check result block with three rows: 权限 通过, 依赖 通过, 冲突 通过. Buttons \"取消\" and filled \"确认安装\".",
)
page(
    "05-04-Skill安装冲突",
    "Skill 安装冲突阻止",
    "The same install modal in a blocked state: the check block shows 冲突 with a clay error glyph and an expanded "
    "reason listing a conflicting installed skill name and the overlapping capability. A short line explains the "
    "install is blocked. The confirm button is disabled and a text link reads \"查看冲突的Skill\".",
)
page(
    "05-05-Skill无自定义助手引导",
    "无自定义dong虾引导",
    "A centered modal titled \"先创建一只属于你的dong虾\" with a medium friendly shrimp illustration, a short paragraph "
    "explaining that Skill hall skills install only to custom assistants and the official ten use built-in "
    "skills, and buttons \"取消\" and a filled \"创建我的dong虾\".",
)
page(
    "05-06-Skill安装进度",
    "Skill 安装进度",
    "A compact progress modal titled \"正在安装\" showing four sequential steps as rows with status glyphs: \"下载Skill包\" "
    "with a thin progress bar at 70 percent, \"校验签名\" pending, \"写入U盘\" pending, \"更新能力列表\" pending. A small gray "
    "line shows the package size and target assistant name. A text \"取消\" button.",
)
page(
    "05-07-Skill已安装管理",
    "Skill 已安装管理",
    "The Skill hall on the 已安装 category: a list grouped by custom assistant, each group header showing the "
    "assistant avatar and name with a count. Rows show skill icon, name, version, an enable toggle, and small "
    "text actions \"更新\", \"停用\", \"卸载\". A top notice bar reads \"2 个Skill可更新\" with a \"全部更新\" button.",
)
page(
    "05-08-Skill卸载确认",
    "Skill 卸载确认",
    "A centered modal titled \"卸载Skill\" naming the skill and target assistant, with a gray reassurance line that "
    "history sessions and generated results are not deleted, and a note that the assistant will lose the related "
    "capability. Buttons \"取消\" and filled clay \"卸载\".",
)
page(
    "05-09-Skill首次使用授权",
    "Skill 首次使用提示",
    "An inline confirmation card inside a chat thread, tinted amber, titled \"该Skill需要以下权限\". It lists three rows "
    "with icons - 执行本地代码, 访问网络, 调用图片生成模型 - each with a one-line explanation, plus an estimated points line. "
    "Buttons \"拒绝\" and filled \"允许并继续\", and a checkbox \"本次会话内不再询问\".",
)

# ---------------------------------------------------------------- 06 积分充值
page(
    "06-01-积分总览",
    "积分总览",
    "A points page: a top hero card showing a large balance \"1,280\" with the label \"当前积分\", a small breakdown "
    "line \"充值获得 1,000 · 赠送 500 · 已消耗 220\", and a filled \"充值\" button. Below, three small stat cards for "
    "本月消耗, 本月任务数, 平均每任务消耗. Then a section \"最近消耗\" as a compact table with columns 时间, 任务, 来源dong虾, "
    "消耗积分, 状态, showing tiny avatars and one row in a gray \"已释放\" state.",
)
page(
    "06-02-充值套餐",
    "充值套餐选择",
    "A recharge page showing four package cards in a row, each with a points amount, a price in CNY, a small "
    "\"赠送\" bonus chip on two of them, and one card marked with a sage \"推荐\" ribbon and a selected sage border. "
    "Below, a payment method section with two large selectable rows: 微信支付 and 支付宝, each with its brand-neutral "
    "glyph and a radio. A summary row shows 应付金额 and a small line about the refund policy with a link "
    "\"充值与退款规则\". A full-width filled \"立即支付\" button.",
)
page(
    "06-03-支付二维码",
    "支付扫码",
    "A centered payment modal titled \"微信支付\" showing a large QR code in a rounded frame, the amount in large "
    "text, a countdown line \"二维码 5分钟内有效\", a small spinner line \"等待支付\", and text links \"已完成支付\" and "
    "\"取消订单\".",
    shell=False,
)
page(
    "06-04-支付成功",
    "支付成功",
    "A centered success modal with a sage check circle, the text \"充值成功\", the points added \"+1,200 积分\", the new "
    "balance line, an order number row with a small copy icon, and buttons \"查看订单\" and filled \"完成\".",
    shell=False,
)
page(
    "06-05-支付失败",
    "支付失败",
    "A centered modal with a clay warning circle titled \"支付未完成\", a short reason line, a gray note that no points "
    "were deducted, an order number row, and buttons \"重新支付\" and \"联系客服\".",
    shell=False,
)
page(
    "06-06-积分流水",
    "积分流水",
    "A transactions page with filter chips \"全部\", \"充值\", \"消耗\", \"赠送\", \"释放\", \"退款\" and a date range picker. "
    "The body is a dense table with columns 时间, 类型, 说明, 变动, 余额, 单号. Positive changes are sage, negative are "
    "clay, one 释放 row is gray. Pagination at the bottom.",
)
page(
    "06-07-订单与发票",
    "订单与发票",
    "An orders page: a table listing recharge orders with columns 订单号, 金额, 积分, 支付方式, 状态, 时间, 操作, where the "
    "操作 column has small text buttons \"申请发票\" or a chip \"已开票\". A right side drawer is open titled \"申请发票\" with "
    "a form containing 发票类型 radio, 名称, 税号, 邮箱 inputs, and buttons 取消 and filled 提交申请.",
)

# ---------------------------------------------------------------- 07 手机渠道
page(
    "07-01-手机渠道列表",
    "手机渠道绑定列表",
    "A channels page listing five platform rows in cards: 微信公众号/服务号, 企业微信, 飞书, 钉钉, QQ. Each row has a "
    "brand-neutral rounded glyph, the platform name, a status area and an action button. Two rows show a sage "
    "\"已绑定\" chip with a masked identity line like \"飞书 · 张**\" and a \"解绑\" text button; three show \"未绑定\" and a "
    "filled \"绑定\" button. A top notice card explains that phone tasks require the USB drive connected and the "
    "Windows client online, and shows a current sage status \"客户端在线\".",
)
page(
    "07-02-渠道绑定扫码",
    "渠道绑定扫码",
    "A centered modal titled \"绑定飞书\" showing a large one-time QR code, a countdown \"二维码 2分钟内有效\", steps listed "
    "as three numbered short lines, and a small security note that the QR code contains no platform secret or "
    "long-lived token. A text link \"刷新二维码\".",
)
page(
    "07-03-渠道绑定确认身份",
    "渠道绑定确认身份",
    "The same modal after scanning: a masked identity card showing a platform avatar placeholder, a masked "
    "nickname \"张**\" and a masked account tail, with the prompt \"确认这是你的飞书账号\". A gray note says the "
    "administrator cannot confirm on the user's behalf. Buttons \"不是我\" and filled \"确认绑定\".",
)
page(
    "07-04-渠道解绑",
    "渠道解绑确认",
    "A centered modal titled \"解绑飞书\" explaining that phone messages will no longer reach dong虾 and that existing "
    "sessions and results on the USB drive are unaffected. Buttons \"取消\" and filled clay \"解绑\".",
)
page(
    "07-05-手机任务在客户端",
    "手机渠道任务执行",
    "The main workspace where the active session shows an inbound task from a phone channel: the user bubble "
    "carries a small platform chip \"来自飞书\" and a tiny device glyph, and the assistant is executing with a task "
    "checklist. The 进行中 tree group shows this task with a platform chip. A slim info banner above the composer "
    "reads \"手机渠道任务正在本机执行\".",
)
page(
    "07-06-客户端离线提示",
    "手机渠道离线说明",
    "The channels page in an offline state: the top notice card turns amber with \"客户端离线 · 手机任务无法执行\" and a short "
    "explanation that the robot will ask the user to bring the client online and that task content is not stored "
    "in the cloud waiting to run. Bind buttons are disabled.",
)

# ---------------------------------------------------------------- 08 设置与账户
page(
    "08-01-设置-通用",
    "设置 通用",
    "A settings page with an inner left nav listing 通用, 账户与安全, U盘与存储, 隐私与数据, 手机渠道, 关于与更新. The 通用 pane "
    "shows grouped setting rows with labels and controls on the right: 语言 select, 启动时自动检测U盘 toggle, "
    "开机自动运行 toggle, 消息提醒 toggle, 默认交付格式 select, 界面缩放 segmented control. Each row has a small gray "
    "helper line.",
)
page(
    "08-02-设置-账户与安全",
    "设置 账户与安全",
    "The settings 账户与安全 pane: an account card with avatar, nickname, masked phone \"138****6021\" and a bound "
    "WeChat row with a masked nickname and 解绑 link. Rows for 修改手机号, 登录设备管理 showing a small list of two "
    "devices with masked serials and last active time, and a clay-tinted 注销账号 row with a short warning line.",
)
page(
    "08-03-设置-U盘与存储",
    "设置 U盘与存储",
    "The settings U盘与存储 pane: a device card with masked serial and a capacity donut or bar showing used and free "
    "space broken down into 会话, 资料, 成果, 临时文件, Skill包 with a small legend. Rows for 临时文件清理 with a size and a "
    "\"清理\" button, 成果保存位置 with a path row and \"打开\" link, and a 重新绑定U盘 row. A sage status line reads "
    "\"当前可以安全退出\" with a filled \"安全退出\" button.",
)
page(
    "08-04-设置-隐私与数据",
    "设置 隐私与数据",
    "The settings 隐私与数据 pane: informational cards explaining local-only storage of sessions and results, what "
    "the cloud stores, and that cloud model tasks send necessary content to providers. Rows link to 用户协议, "
    "隐私政策, 充值与退款规则 with small external glyphs, plus a 导出我的云端个人信息 row with a request button and a "
    "注销账号 row.",
)
page(
    "08-05-设置-关于与更新",
    "设置 关于与更新",
    "The settings 关于与更新 pane: the dongclaw logo with version \"客户端 v1.0.3\", rows for 组件版本 listing Python, rg "
    "and toolchain versions in a compact grid, an update card showing \"发现新版本 v1.1.0\" with a changelog list and "
    "a filled \"更新\" button, and a 公告 section with two announcement rows and dates.",
)
page(
    "08-06-详细自检诊断",
    "详细自检诊断",
    "A diagnostics modal titled \"详细诊断\" with a dense two-column list of check items and results: hardware, "
    "authorization, workspace read/write, free space, component integrity, U-disk tool integrity and network latency. "
    "Each row shows a status glyph and a small technical "
    "value. A footer has \"复制诊断信息\" and \"重新检测\" buttons.",
)

# ---------------------------------------------------------------- 09 通用与异常
page(
    "09-01-通知中心",
    "通知中心",
    "A right-side drawer titled \"通知\" over the workspace, with filter tabs \"全部\", \"任务\", \"账户\", \"公告\". A list of "
    "notification rows each with a small type glyph, a title, a one-line body and a relative time, one unread row "
    "carrying a sage dot. A footer text button \"全部标记为已读\".",
)
page(
    "09-02-全局错误与网络异常",
    "网络异常",
    "The workspace with a slim clay-tinted global banner under the title bar reading \"网络连接异常，正在重试\" with a small "
    "spinner and a \"重试\" text button, plus a lower-right toast showing a failed request with a short reason. The "
    "composer is disabled.",
)
page(
    "09-03-积分不足",
    "积分不足",
    "A centered modal titled \"积分不足\" showing the required points versus current balance as two contrasting rows, a "
    "short line about the task being paused rather than failed, and buttons \"取消\" and a filled \"去充值\".",
)
page(
    "09-04-空状态集合",
    "空状态集合",
    "A design-sheet style screen showing four empty-state blocks arranged in a 2x2 grid on the warm sand canvas, "
    "each a rounded card with a small friendly shrimp illustration, a headline and a short gray line plus one "
    "button: 没有成果, 没有会话, 没有通知, 搜索无结果. Keep them visually consistent and restrained.",
    shell=False,
)
page(
    "09-05-设计规范总览",
    "设计规范总览",
    "A design system reference sheet on the warm sand canvas, laid out as labeled sections: a color palette row "
    "with named swatches for canvas, card, border, text primary, text secondary, sage accent and clay accent, each "
    "swatch showing its hex code; a typography scale showing five Chinese text sizes with labels; a components row "
    "showing button variants (filled, outlined, text, disabled), input, select, checkbox, radio, toggle, chips, "
    "tags and a small table header; an icon row of twelve monoline icons; a radius and shadow specimen row; and a "
    "row of the ten circular shrimp avatars at two sizes. Clean, organized, evenly spaced, like a real design "
    "system page.",
    shell=False,
)
page(
    "09-06-头像库选择",
    "平台头像库选择",
    "A centered modal titled \"选择头像\" with two tabs \"平台头像库\" (active) and \"AI生成\". The library tab shows category "
    "chips \"全部\", \"dong虾家族\", \"办公\", \"抽象\", \"节日\" and a scrollable grid of about 24 circular avatar options, a "
    "mix of cute shrimp variants and simple abstract marks, one selected with a sage ring. A small gray line reads "
    "\"头像库由平台维护，可能会新增\". Buttons \"取消\" and filled \"使用\".",
)


def build():
    out = {"base": "{{BODY}}", "items": []}
    items = []
    for p in PAGES:
        parts = [HEADER, ""]
        parts.append("SCREEN: " + p["title"] + ".")
        parts.append("")
        if p["shell"]:
            parts.append(SHELL)
        parts.append(p["body"])
        parts.append("")
        parts.append(CHARACTER)
        parts.append("")
        parts.append(TYPO)
        parts.append("")
        parts.append(FOOTER)
        items.append({"id": p["id"], "style": "", "extra": "", "prompt": "\n".join(parts)})
    out["items"] = items
    return out


def main():
    spec = build()
    # gen_ui.py expects base + style substitution; emit prompts directly instead.
    flat = {"base": "{{STYLE}}", "items": [
        {"id": it["id"], "style": it["prompt"]} for it in spec["items"]
    ]}
    dst = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "tmp", "spec_full_ui.json")
    dst = os.path.normpath(dst)
    with io.open(dst, "w", encoding="utf-8") as fh:
        json.dump(flat, fh, ensure_ascii=False, indent=1)
    print("pages: %d" % len(flat["items"]))
    print("spec: %s" % dst)
    lens = [len(it["style"]) for it in flat["items"]]
    print("prompt chars min %d max %d" % (min(lens), max(lens)))


if __name__ == "__main__":
    main()
