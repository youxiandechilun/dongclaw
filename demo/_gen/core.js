/* Shared demo data + page renderers for dongclaw admin visual previews. */
(function (global) {
  const ID = {
    admin: "01J8K3M7N2P4Q5R6S7T8V9W0X",
    u1: "01J9A2B3C4D5E6F7G8HJKMNPQ",
    u2: "01J9B3C4D5E6F7G8HJKMNPQRS",
    u3: "01J9C4D5E6F7G8HJKMNPQRSTV",
    u4: "01J9D5E6F7G8HJKMNPQRSTVWX",
    o1: "01JA2B3C4D5E6F7G8HJKMNPQR",
    o2: "01JA3C4D5E6F7G8HJKMNPQRST",
    o3: "01JA4D5E6F7G8HJKMNPQRSTVW",
    t1: "01JB2C3D4E5F6G7H8JKMNPQRS",
    t2: "01JB3D4E5F6G7H8JKMNPQRSTV",
    t3: "01JB4E5F6G7H8JKMNPQRSTVWX",
    tx1: "01JC2D3E4F5G6H7JKMNPQRSTV",
    tx2: "01JC3E4F5G6H7JKMNPQRSTVWX",
    pkg1: "01JD2E3F4G5H6JKMNPQRSTVWX",
    gift1: "01JE2F3G4H5JKMNPQRSTVWXYZ",
    pay1: "01JF2G3H4JKMNPQRSTVWXYZ01",
    cb1: "01JG2H3JKMNPQRSTVWXYZ0123",
    rec1: "01JH2JKMNPQRSTVWXYZ012345",
    inv1: "01JK2M3N4P5Q6R7S8T9V0W1X2",
    req1: "01JM2N3P4Q5R6S7T8V9W0X1Y2",
    ex1: "01JN2P3Q4R5S6T7V8W9X0Y1Z2",
    skill1: "01JP2Q3R4S5T6V7W8X9Y0Z123",
    asst1: "01JQ2R3S4T5V6W7X8Y9Z01234",
    conn1: "01JR2S3T4V5W6X7Y8Z0123456",
    model1: "01JS2T3V4W5X6Y7Z012345678",
    route1: "01JT2V3W4X5Y6Z0123456789A",
    rule1: "01JV2W3X4Y5Z0123456789ABC",
    price1: "01JW2X3Y4Z0123456789ABCDE",
    ch1: "01JX2Y3Z0123456789ABCDEFG",
    bind1: "01JY2Z0123456789ABCDEFGHJ",
    rel1: "01JZ0123456789ABCDEFGHJKM",
    doc1: "01K0123456789ABCDEFGHJKMN",
    ann1: "01K123456789ABCDEFGHJKMNP",
    cred1: "01K23456789ABCDEFGHJKMNPQ",
    log1: "01K3456789ABCDEFGHJKMNPQR"
  };

  function fen(v) {
    if (v === null || v === undefined) return "暂不可用";
    const n = Number(v);
    const sign = n < 0 ? "-" : "";
    const abs = Math.abs(n);
    const yuan = String(Math.floor(abs / 100));
    const cents = String(abs % 100).padStart(2, "0");
    return sign + "¥" + yuan.replace(/\B(?=(\d{3})+(?!\d))/g, ",") + "." + cents;
  }

  function pts(v) {
    if (v === null || v === undefined) return "暂不可用";
    return String(v).replace(/\B(?=(\d{3})+(?!\d))/g, ",");
  }

  function na(v) {
    return v === null || v === undefined || v === "" ? "暂不可用" : v;
  }

  const NAV = [
    {
      key: "data",
      name: "数据中心",
      items: [
        { id: "dashboard", name: "经营仪表盘" },
        { id: "exceptions", name: "异常中心" }
      ]
    },
    {
      key: "billing",
      name: "用户与账务",
      items: [
        { id: "users", name: "用户列表" },
        { id: "orders", name: "充值订单" },
        { id: "points", name: "积分流水" },
        { id: "packages", name: "套餐与赠送" },
        { id: "payments", name: "支付渠道" },
        { id: "invoices", name: "发票管理" },
        { id: "requests", name: "用户请求" }
      ]
    },
    {
      key: "aiops",
      name: "AI运营",
      items: [
        { id: "tasks", name: "任务记录" },
        { id: "usage", name: "用量与成本" },
        { id: "audit", name: "积分成本核对" },
        { id: "monitor", name: "AI服务监控" }
      ]
    },
    {
      key: "product",
      name: "产品配置",
      items: [
        { id: "official", name: "官方dong虾" },
        { id: "avatars", name: "用户头像库" },
        { id: "custom", name: "自定义dong虾运营" },
        { id: "skills", name: "Skill大厅管理" },
        { id: "aisvc", name: "AI服务配置" },
        { id: "channels", name: "手机聊天渠道" },
        { id: "releases", name: "客户端版本" },
        { id: "legal", name: "协议与公告" }
      ]
    },
    {
      key: "system",
      name: "系统管理",
      items: [
        { id: "authcfg", name: "账号与登录" },
        { id: "messages", name: "消息与验证码" },
        { id: "security", name: "安全与风控" },
        { id: "sysstatus", name: "系统状态" },
        { id: "oplogs", name: "操作记录" },
        { id: "settings", name: "基础设置" }
      ]
    }
  ];

  const PAGE_META = {};
  NAV.forEach((g) => g.items.forEach((it) => { PAGE_META[it.id] = { group: g.name, name: it.name, groupKey: g.key }; }));

  function badge(text, kind) {
    return `<span class="badge badge-${kind || "neutral"}">${text}</span>`;
  }

  function pager(total, page, size) {
    return `<div class="pager">
      <span class="muted">共 ${total} 条 · 第 ${page} / ${Math.max(1, Math.ceil(total / size))} 页 · 每页 ${size}</span>
      <div class="pager-btns">
        <button class="btn btn-ghost" disabled>上一页</button>
        <button class="btn btn-ghost is-active">1</button>
        <button class="btn btn-ghost">2</button>
        <button class="btn btn-ghost">下一页</button>
      </div>
    </div>`;
  }

  function filters(fields, extra) {
    return `<div class="filters">
      ${fields.map((f) => {
        if (f.type === "select") {
          return `<label class="field"><span>${f.label}</span><select>${f.options.map((o) => `<option>${o}</option>`).join("")}</select></label>`;
        }
        if (f.type === "date") {
          return `<label class="field"><span>${f.label}</span><input type="date" value="${f.value || "2026-08-16"}"></label>`;
        }
        return `<label class="field"><span>${f.label}</span><input type="search" placeholder="${f.ph || ""}"></label>`;
      }).join("")}
      <div class="filter-actions">
        <button class="btn btn-primary">查询</button>
        <button class="btn btn-ghost">重置筛选</button>
        ${extra || ""}
      </div>
    </div>`;
  }

  function table(cols, rows) {
    return `<div class="table-wrap"><table>
      <thead><tr>${cols.map((c) => `<th>${c}</th>`).join("")}</tr></thead>
      <tbody>${rows.map((r) => `<tr>${r.map((c) => `<td>${c}</td>`).join("")}</tr>`).join("")}</tbody>
    </table></div>`;
  }

  function pageHead(title, desc, actions) {
    return `<div class="page-head">
      <div>
        <h1>${title}</h1>
        <p class="page-desc">${desc}</p>
      </div>
      <div class="page-actions">${actions || ""}</div>
    </div>`;
  }

  function kv(pairs) {
    return `<dl class="kv">${pairs.map(([k, v]) => `<div><dt>${k}</dt><dd>${v}</dd></div>`).join("")}</dl>`;
  }

  function tabs(items, active) {
    return `<div class="tabs">${items.map((t, i) => `<button class="tab${(active || 0) === i ? " is-on" : ""}" data-tab="${i}">${t}</button>`).join("")}</div>`;
  }

  function flow(steps, current) {
    return `<ol class="flow">${steps.map((s, i) => `<li class="${i < current ? "done" : i === current ? "now" : ""}">${s}</li>`).join("")}</ol>`;
  }

  function spark(values, color) {
    const w = 320, h = 72, max = Math.max(...values, 1), min = Math.min(...values, 0);
    const pts = values.map((v, i) => {
      const x = (i / (values.length - 1)) * w;
      const y = h - ((v - min) / (max - min || 1)) * (h - 8) - 4;
      return `${x},${y}`;
    }).join(" ");
    return `<svg class="spark" viewBox="0 0 ${w} ${h}" width="${w}" height="${h}" aria-hidden="true"><polyline fill="none" stroke="${color || "currentColor"}" stroke-width="2" points="${pts}"/></svg>`;
  }

  function bars(values) {
    const max = Math.max(...values, 1);
    return `<div class="bars">${values.map((v) => `<i style="height:${Math.round((v / max) * 100)}%"></i>`).join("")}</div>`;
  }

  function confirmBtn(label, kind, payload) {
    return `<button class="btn ${kind || "btn-danger"}" data-confirm='${JSON.stringify(payload)}'>${label}</button>`;
  }

  function renderDashboard() {
    return pageHead("经营仪表盘", "查看整体经营与运行情况。充值金额不等于已实现收入；已消费积分折算金额当前无折算规则。", `<span class="muted">统计范围 今日 · 刷新 2026-08-16 14:32</span>`) +
      `<div class="metric-grid">
        <article class="metric"><h3>累计用户数</h3><strong>12,486</strong><em>今日新增 +38</em></article>
        <article class="metric"><h3>今日充值金额</h3><strong>${fen(186500)}</strong><em>本月累计 ${fen(4289600)}</em></article>
        <article class="metric"><h3>今日积分消耗</h3><strong>${pts(84210)}</strong><em>较昨日 -6.2%</em></article>
        <article class="metric"><h3>今日上游 AI 实际成本</h3><strong>${fen(12680)}</strong><em>按供应商分别记账</em></article>
        <article class="metric"><h3>今日任务数量与成功率</h3><strong>1,264 / 97.4%</strong><em>失败 33 · 待结算 8</em></article>
        <article class="metric warn"><h3>AI 服务账户余额预警</h3><strong>主文本服务</strong><em>预计可用 4 天 · 余额单独展示，不合成总额</em></article>
      </div>
      <div class="split">
        <section class="panel">
          <header><h2>经营趋势</h2>
            <div class="seg">${["今日", "最近 7 天", "最近 30 天", "本月", "自定义"].map((x, i) => `<button class="seg-btn${i === 1 ? " is-on" : ""}">${x}</button>`).join("")}</div>
          </header>
          <div class="legend">
            <span>充值金额</span><span>已消费积分折算金额</span><span>上游 AI 实际成本</span><span>经营差额</span>
          </div>
          ${spark([42, 58, 51, 73, 66, 80, 77], "var(--accent)")}
          <div class="stat-row">
            <div><label>充值金额</label><b>${fen(968400)}</b></div>
            <div><label>已消费积分折算金额</label><b>暂不可用</b></div>
            <div><label>上游 AI 实际成本</label><b>${fen(81230)}</b></div>
            <div><label>经营差额</label><b>暂不可用</b></div>
          </div>
          <p class="hint">consumedPointValue 与 operatingDifference 当前返回 null，按不可用展示，不自行折算。</p>
        </section>
        <section class="panel">
          <header><h2>用户与任务趋势</h2></header>
          <div class="mini-grid">
            <div><label>新增用户</label>${bars([8, 12, 9, 15, 11, 18, 14])}<b>87</b></div>
            <div><label>活跃用户</label>${bars([40, 44, 39, 51, 48, 55, 52])}<b>1,204</b></div>
            <div><label>充值用户</label>${bars([6, 8, 5, 9, 7, 10, 8])}<b>53</b></div>
            <div><label>首次充值用户</label>${bars([2, 3, 2, 4, 3, 5, 3])}<b>22</b></div>
          </div>
          <div class="stat-row">
            <div><label>总任务</label><b>8,412</b></div>
            <div><label>成功 / 失败</label><b>8,190 / 222</b></div>
            <div><label>平均耗时</label><b>6.8s</b></div>
            <div><label>成功率</label><b>97.4%</b></div>
          </div>
        </section>
      </div>
      <section class="panel">
        <header><h2>官方 dong虾排行</h2></header>
        ${table(["名称", "使用人数", "任务数量", "积分消耗", "上游成本", "平均单次成本", "成功率"], [
          ["dong办公", "3,842", "2,110", pts(21040), fen(3120), fen(148), "98.1%"],
          ["dong写作", "3,201", "1,804", pts(18620), fen(2890), fen(160), "97.6%"],
          ["dong研究", "2,774", "1,266", pts(15410), fen(2410), fen(190), "96.8%"],
          ["dong设计", "1,988", "902", pts(12880), fen(3340), fen(370), "95.4%"]
        ])}
      </section>
      <div class="split">
        <section class="panel">
          <header><h2>自定义 dong虾与 Skill</h2></header>
          ${kv([
            ["已创建自定义 dong虾", "4,186"],
            ["今日新建", "27"],
            ["AI 创建向导完成率", "71.4%"],
            ["头像生成次数 / 成本", "312 / " + fen(890)],
            ["已安装 Skill", "9,044"],
            ["今日 Skill 安装", "64"],
            ["活跃自定义 dong虾", "1,572"]
          ])}
          <p class="hint">仅展示汇总统计，不展示用户完整角色指令和自定义头像内容。</p>
        </section>
        <section class="panel">
          <header><h2>状态与提醒</h2></header>
          ${table(["连接", "余额", "今日扣费", "最近同步", "平均响应", "预计可用"], [
            ["主文本服务", "USD 186.40", fen(6420), "14:28", "812ms", "4 天"],
            ["图片生成", "CNY 920.00", fen(2180), "14:20", "1.4s", "18 天"],
            ["视频生成", "USD 40.15", fen(4080), "13:55", "2.1s", "3 天"]
          ])}
          <p class="hint">不同供应商、币种和计费单位不合成一个余额。</p>
          <h3 class="sub">近期高优先级异常</h3>
          <ul class="list">
            <li>${badge("HIGH", "warn")} 支付回调验签失败 · ${ID.ex1}</li>
            <li>${badge("MEDIUM", "info")} 已支付超过五分钟仍未到账 · 订单 ${ID.o2}</li>
          </ul>
        </section>
      </div>`;
  }

  function renderExceptions() {
    return pageHead("异常中心", "需要管理员处理的工作队列。类型筛选仅提供后端实际产生的 3 类异常。", confirmBtn("解决选中", "btn-primary", { title: "解决异常", impact: "将异常 01JN2P3Q4R5S6T7V8W9X0Y1Z2 从 OPEN 转为 RESOLVED。", recover: "不可自动恢复，必要时重新打开需后端补接口。", reason: true })) +
      filters([
        { label: "关键词", ph: "异常编号 / 关联对象" },
        { type: "select", label: "异常类型", options: ["全部类型", "支付回调验签失败或处理异常", "已支付超过五分钟仍未到账", "AI 任务成功超过五分钟仍未结算"] },
        { type: "select", label: "状态", options: ["全部状态", "待处理 OPEN", "处理中 PROCESSING", "已解决 RESOLVED", "已忽略 IGNORED", "需要观察 WATCHING"] },
        { type: "select", label: "级别", options: ["全部级别", "LOW", "MEDIUM", "HIGH", "CRITICAL"] }
      ]) +
      table(["异常编号", "类型", "级别", "状态", "关联对象", "发生时间", "影响范围", "建议操作", "操作"], [
        [ID.ex1, "支付回调验签失败或处理异常", badge("HIGH", "warn") + " HIGH", badge("待处理", "warn"), "回调 " + ID.cb1, "2026-08-16 13:08", "1 笔订单未到账", "核对签名后重处理回调", `<button class="link" data-go="exception-detail">详情</button>`],
        ["01JN3Q4R5S6T7V8W9X0Y1Z234", "已支付超过五分钟仍未到账", badge("MEDIUM", "info") + " MEDIUM", badge("处理中", "info"), "订单 " + ID.o2, "2026-08-16 12:51", "用户积分未入账", "查询渠道状态", `<button class="link" data-go="exception-detail">详情</button>`],
        ["01JN4R5S6T7V8W9X0Y1Z2345", "AI 任务成功超过五分钟仍未结算", badge("LOW", "neutral") + " LOW", badge("观察中", "neutral"), "任务 " + ID.t2, "2026-08-16 11:22", "1 笔积分预留未结算", "核对任务阶段", `<button class="link" data-go="exception-detail">详情</button>`]
      ]) +
      pager(17, 1, 20) +
      `<section class="panel">
        <header><h2>异常详情 ${ID.ex1}</h2></header>
        ${kv([
          ["类型", "PAYMENT_CALLBACK_ABNORMAL"],
          ["级别", "HIGH（不仅依赖颜色）"],
          ["状态", "OPEN"],
          ["乐观锁 version", "3"],
          ["关联订单", ID.o1],
          ["发生时间", "2026-08-16 13:08:21"]
        ])}
        <h3 class="sub">处理记录</h3>
        ${table(["动作", "前状态", "后状态", "原因", "操作人", "时间"], [
          ["创建", "—", "OPEN", "回调验签失败", "system", "13:08:21"]
        ])}
        <div class="btn-row">
          ${confirmBtn("解决", "btn-primary", { title: "解决异常", impact: "状态 OPEN → RESOLVED，需填写真实原因，最长 500 字。", recover: "解决后不自动重开。", reason: true })}
          ${confirmBtn("忽略", "btn-ghost", { title: "忽略异常", impact: "状态 OPEN → IGNORED。", recover: "忽略后不再进入待处理队列。", reason: true })}
          ${confirmBtn("标记观察", "btn-ghost", { title: "标记观察", impact: "状态 OPEN → WATCHING。", recover: "可继续跟进渠道账单。", reason: true })}
        </div>
      </section>`;
  }

  function renderUsers() {
    return pageHead("用户列表", "联系方式默认脱敏。详情不返回明文手机号或邮箱。", `<button class="btn btn-primary" data-go="user-detail">查看详情</button>`) +
      filters([
        { type: "date", label: "注册开始" },
        { type: "date", label: "最近活跃" },
        { type: "select", label: "是否充值", options: ["全部", "已充值", "未充值"] },
        { type: "select", label: "用户状态", options: ["全部", "正常", "冻结"] },
        { type: "select", label: "自定义 dong虾", options: ["全部", "已创建", "未创建"] },
        { type: "select", label: "是否安装 Skill", options: ["全部", "已安装", "未安装"] },
        { type: "select", label: "客户端版本", options: ["全部", "1.4.2", "1.4.1", "1.3.8"] }
      ]) +
      table(["用户编号", "手机号/邮箱", "注册时间", "最近活跃", "当前积分", "累计充值", "累计消耗", "任务数", "官方dong虾", "自定义dong虾", "已装Skill", "状态", "客户端", "操作"], [
        [ID.u1, "138****2610", "2026-03-12 09:18", "2026-08-16 13:44", pts(12840), fen(29900), pts(18620), "214", "6", "3", "8", badge("正常", "ok"), "1.4.2", `<button class="link" data-go="user-detail">详情</button>`],
        [ID.u2, "w***@mail.com", "2026-05-02 21:03", "2026-08-15 22:10", pts(620), fen(0), pts(380), "17", "2", "0", "0", badge("正常", "ok"), "1.4.1", `<button class="link" data-go="user-detail">详情</button>`],
        [ID.u3, "159****8841", "2026-01-28 11:40", "2026-08-16 08:02", pts(0), fen(9900), pts(9900), "88", "4", "1", "2", badge("冻结", "bad"), "1.3.8", `<button class="link" data-go="user-detail">详情</button>`],
        [ID.u4, "186****3309", "2026-07-19 16:27", "2026-08-16 14:01", pts(5400), fen(6800), pts(2100), "41", "3", "2", "5", badge("正常", "ok"), "1.4.2", `<button class="link" data-go="user-detail">详情</button>`]
      ]) +
      pager(12486, 1, 20);
  }

  function renderUserDetail() {
    return `<button class="btn btn-ghost" data-go="users">返回列表</button>` +
      pageHead("用户详情 " + ID.u1, "后台不默认展示完整聊天、办公资料、自定义角色指令和 U 盘成果。") +
      `<div class="chip-row">${badge("正常", "ok")}<span class="mono">${ID.u1}</span><span>allowedActions: VIEW, FREEZE, ADJUST_POINTS</span></div>` +
      tabs(["用户概况", "积分账户", "充值订单", "任务记录", "U 盘授权绑定", "自定义dong虾汇总", "Skill安装记录", "登录记录", "操作记录"], 0) +
      `<div class="split">
        <section class="panel">${kv([
          ["脱敏联系方式", "138****2610"],
          ["注册时间", "2026-03-12 09:18"],
          ["最近活跃", "2026-08-16 13:44"],
          ["当前积分", pts(12840)],
          ["累计充值", fen(29900)],
          ["累计消耗", pts(18620)],
          ["任务数量", "214"],
          ["官方 / 自定义 dong虾", "6 / 3"],
          ["已安装 Skill", "8"],
          ["最后客户端", "1.4.2"]
        ])}</section>
        <section class="panel">
          <h3 class="sub">危险操作</h3>
          ${confirmBtn("冻结用户", "btn-danger", { title: "冻结用户", impact: "用户 " + ID.u1 + " 将无法登录。在线会话按账号与登录配置失效。进行中任务 1 个将无法继续提交。", recover: "可通过恢复用户解冻。", reason: true })}
          ${confirmBtn("调整积分", "btn-ghost", { title: "人工扣减积分", impact: "将从用户积分账户扣减，产生人工扣减流水。必须携带原因与 Idempotency-Key。", recover: "不可编辑流水，只能再记反向流水。", reason: true })}
          ${confirmBtn("冻结 U 盘授权", "btn-ghost", { title: "冻结丢失或损坏 U 盘授权", impact: "旧设备授权失效。账户和积分保留，旧 U 盘中的会话、资料和成果默认无法恢复。", recover: "需另行创建重绑批准，用户在新 U 盘激活。", reason: true })}
        </section>
      </div>
      <section class="panel">
        <header><h2>U 盘授权绑定</h2></header>
        ${table(["绑定编号", "设备摘要", "状态", "绑定时间", "最后使用", "操作"], [
          ["01K456789ABCDEFGHJKMNPQRS", "USB · ****A29C", badge("有效", "ok"), "2026-03-12", "2026-08-16 13:40", confirmBtn("冻结授权", "btn-ghost", { title: "冻结 U 盘授权", impact: "冻结后需批准重新绑定。有效授权设备上限由基础设置控制。", recover: "账户积分保留，旧盘内容不可恢复。", reason: true })]
        ])}
      </section>
      <section class="panel">
        <header><h2>自定义 dong虾汇总</h2></header>
        ${kv([["助手数量", "3"], ["平均安装 Skill", "2.6"], ["活跃助手", "2"]])}
        <p class="hint">仅统计数量，不返回角色指令正文。</p>
      </section>`;
  }

  function renderOrders() {
    return pageHead("充值订单", "支付状态和积分到账状态是两个独立字段。禁止把失败订单直接改成支付成功。") +
      filters([
        { label: "订单号 / 用户", ph: ID.o1 },
        { type: "select", label: "支付渠道", options: ["全部", "WECHAT_PAY", "ALIPAY"] },
        { type: "select", label: "支付状态", options: ["全部", "待支付", "支付处理中", "支付成功", "到账成功", "支付失败", "已关闭", "退款处理中", "已退款", "回调异常"] },
        { type: "select", label: "到账状态", options: ["全部", "未到账", "到账成功", "到账延迟"] }
      ], `<span class="hint">不提供当页假导出。后端暂无导出接口。</span>`) +
      table(["订单编号", "用户", "充值金额", "基础积分", "赠送积分", "支付渠道", "渠道订单号", "支付状态", "积分到账", "创建时间", "支付时间", "退款状态", "操作"], [
        [ID.o1, ID.u1, fen(6800), "6000", "800", "WECHAT_PAY", "4200001****8821", badge("到账成功", "ok"), badge("到账成功", "ok"), "08-16 10:12", "10:13", "无", `<button class="link" data-go="order-detail">详情</button>`],
        [ID.o2, ID.u3, fen(9900), "9000", "900", "ALIPAY", "20260816****3310", badge("支付成功", "info"), badge("未到账", "warn"), "08-16 12:46", "12:47", "无", `<button class="link" data-go="order-detail">详情</button>`],
        [ID.o3, ID.u4, fen(3000), "2800", "200", "WECHAT_PAY", "4200001****1102", badge("回调异常", "bad"), badge("未到账", "warn"), "08-16 13:07", "—", "无", `<button class="link" data-go="order-detail">详情</button>`]
      ]) +
      pager(842, 1, 20);
  }

  function renderOrderDetail() {
    return `<button class="btn btn-ghost" data-go="orders">返回列表</button>` +
      pageHead("订单详情 " + ID.o2, "人工补单只能通过积分调整完成，没有把失败订单改成成功的接口。") +
      kv([
        ["用户", ID.u3],
        ["充值金额", fen(9900)],
        ["基础 / 赠送积分", "9000 / 900"],
        ["支付渠道", "ALIPAY"],
        ["渠道订单号", "20260816****3310"],
        ["支付状态", "支付成功"],
        ["积分到账状态", "未到账"],
        ["退款状态", "无"]
      ]) +
      `<div class="btn-row">
        <button class="btn btn-primary">查询支付渠道状态</button>
        ${confirmBtn("发起退款", "btn-danger", { title: "发起退款", impact: "订单 " + ID.o2 + " 将进入退款处理中，积分保持冻结直至渠道确认。需 Idempotency-Key。", recover: "查不到结果时保持待确认，不是已退款。已开票订单退款后必须红冲。", reason: true })}
      </div>
      <h3 class="sub">关联积分流水 / 回调</h3>
      ${table(["对象", "编号", "说明"], [["积分流水", ID.tx1, "充值到账（待生成）"], ["支付回调", ID.cb1, "签名失败"]])}`;
  }

  function renderPoints() {
    return pageHead("积分流水", "流水不可编辑或删除。错误只能通过新增反向流水纠正。") +
      filters([
        { label: "流水号 / 用户", ph: ID.tx1 },
        { type: "select", label: "流水类型", options: ["全部", "注册赠送", "充值到账", "活动赠送", "任务预留", "任务结算", "任务失败返还", "人工增加", "人工扣减", "退款扣回", "积分过期"] }
      ]) +
      table(["流水编号", "用户", "流水类型", "变动积分", "变动后余额", "关联任务/订单", "创建时间", "说明", "操作来源"], [
        [ID.tx1, ID.u1, badge("任务结算", "info"), "-126", pts(12840), "任务 " + ID.t1, "08-16 13:44", "普通文本任务结算", "system"],
        [ID.tx2, ID.u1, badge("充值到账", "ok"), "+6800", pts(12966), "订单 " + ID.o1, "08-16 10:13", "套餐 68 元档", "payment"],
        ["01JC4F5G6H7JKMNPQRSTVWXY1", ID.u3, badge("任务预留", "warn"), "-80", pts(0), "任务 " + ID.t3, "08-16 08:02", "预留未结算", "system"],
        ["01JC5G6H7JKMNPQRSTVWXY12", ID.u4, badge("注册赠送", "ok"), "+300", pts(300), "—", "07-19 16:27", "新用户赠送", "gift-rule"]
      ]) +
      pager(40920, 1, 20) +
      `<p class="hint">人工调整入口在用户详情，扣减属于危险操作。</p>`;
  }

  function renderPackages() {
    return pageHead("套餐与赠送", "未发布套餐可 PATCH；已发布套餐需创建新版本。赠送规则没有 PATCH，编辑即基于当前版本创建新草稿。") +
      tabs(["充值套餐", "注册赠送", "活动赠送", "规则版本"], 0) +
      `<section class="panel">
        <header><h2>充值套餐</h2><button class="btn btn-primary">创建套餐草稿</button></header>
        ${table(["套餐名称", "支付金额", "基础积分", "赠送积分", "推荐", "生效 / 失效", "购买限制", "启用状态", "版本"], [
          ["入门 30", fen(3000), "2800", "200", "否", "长期 / —", "无", badge("已发布", "ok"), "v3"],
          ["常用 68", fen(6800), "6000", "800", "是", "长期 / —", "无", badge("已发布", "ok"), "v5"],
          ["加量 99", fen(9900), "9000", "1200", "否", "2026-08-01 / 2026-09-30", "每用户 3 次", badge("草稿", "neutral"), "v6"]
        ])}
        ${flow(["创建草稿", "修改未发布套餐", "发布套餐版本"], 1)}
      </section>
      <section class="panel">
        <header><h2>注册 / 活动赠送</h2></header>
        ${table(["规则", "赠送积分", "有效期", "需验证手机/邮箱", "可用于图片视频", "活动时间", "每用户次数", "状态"], [
          ["注册赠送", "300", "90 天", "是", "否", "—", "1", badge("已发布", "ok")],
          ["八月回流", "200", "30 天", "是", "是", "08-01 ~ 08-31", "1", badge("草稿", "neutral")]
        ])}
        <p class="hint">修改赠送规则 = 创建新版本再发布，并写入操作记录。</p>
      </section>`;
  }

  function renderPayments() {
    return pageHead("支付渠道", "微信支付与支付宝相互独立。不能直接编辑生效配置。敏感凭据提交后不可回读明文。") +
      tabs(["渠道总览", "微信支付", "支付宝", "支付回调", "退款与对账", "配置版本"], 0) +
      `<section class="panel">
        <header><h2>渠道总览</h2></header>
        ${table(["渠道", "环境", "配置状态", "允许新订单", "允许退款", "最近校验", "最近成功支付", "最近成功回调", "今日订单/成功率/金额", "证书有效期", "生效版本"], [
          ["微信支付 Native", "生产", badge("ACTIVE", "ok"), "是", "是", "08-15 通过", "08-16 10:13", "08-16 10:13", "41 / 97.5% / " + fen(126800), "2027-03-01", "v12"],
          ["支付宝当面付", "生产", badge("ERROR", "bad"), "否", "是", "08-16 失败", "08-16 12:47", "08-16 12:47", "18 / 88.8% / " + fen(59800), "2026-12-11", "v9"]
        ])}
      </section>
      <div class="split">
        <section class="panel">
          <header><h2>微信支付 Native</h2></header>
          ${kv([
            ["商户号", "16********01"],
            ["应用 AppID", "wx********a1"],
            ["商户证书序列号", "5C2A********91"],
            ["商户私钥", "已配置 · 凭据 " + ID.cred1 + " · 更新 08-01 · 不可回读"],
            ["API v3 密钥", "已配置 · 凭据 01K2B3C4D5E6F7G8HJKMNPQRS · 不可回读"],
            ["平台证书", "已配置 · 有效期 2027-03-01"],
            ["支付结果通知地址", "https://api.dongclaw.example/api/payment/v1/wechat（只读）"],
            ["订单有效时间", "15 分钟"],
            ["退款", "启用"],
            ["环境 / 版本", "生产 / v12"]
          ])}
          ${flow(["创建草稿", "填写非敏感参数和凭据引用", "真实校验", "二次确认发布", "新版本生效"], 4)}
        </section>
        <section class="panel">
          <header><h2>支付宝当面付 · RSA2</h2></header>
          ${kv([
            ["应用 AppID", "2021********0044"],
            ["签名算法", "RSA2（固定）"],
            ["应用私钥", "已配置 · 凭据 01K3C4D5E6F7G8HJKMNPQRSTV · 不可回读"],
            ["支付宝公钥", "已配置"],
            ["网关地址", "https://openapi.alipay.com/gateway.do"],
            ["异步通知地址", "https://api.dongclaw.example/api/payment/v1/alipay（只读）"],
            ["状态", "ERROR · 最近校验失败"]
          ])}
          <div class="btn-row">
            <button class="btn btn-primary">创建新草稿</button>
            <button class="btn btn-ghost">真实校验</button>
            ${confirmBtn("发布", "btn-ghost", { title: "发布支付渠道配置", impact: "新版本将替换支付宝当前生效配置。沙箱配置不能发到生产。", recover: "可从历史版本 restore-as-draft 后重新校验发布。", reason: true })}
            ${confirmBtn("停用最后一个可用渠道前检查", "btn-danger", { title: "停用支付渠道", impact: "当前支付宝已异常。若再停用微信，必须先关闭新建充值订单。预计影响客户端用户 12,486。", recover: "需重新发布 ACTIVE 配置。", reason: true })}
          </div>
        </section>
      </div>
      <section class="panel">
        <header><h2>支付回调</h2></header>
        ${table(["回调编号", "渠道", "渠道订单号", "本地订单号", "签名验证", "业务结果", "接收时间", "处理次数", "最后处理", "失败原因", "关联异常"], [
          [ID.cb1, "WECHAT_PAY", "4200001****1102", ID.o3, badge("失败", "bad"), "未入账", "13:08", "3", "13:20", "验签失败", ID.ex1]
        ])}
        ${confirmBtn("幂等重处理", "btn-primary", { title: "重处理失败回调", impact: "仅对符合条件的失败回调执行。后端保证幂等，不会重复增加积分。", recover: "成功回调不允许重处理。", reason: true })}
      </section>
      <section class="panel">
        <header><h2>退款与对账</h2></header>
        ${kv([
          ["允许后台发起退款", "是"],
          ["单笔退款确认", "需原因 + 二次确认"],
          ["退款结果同步周期", "5 分钟"],
          ["每日账单下载", "06:30"],
          ["自动对账", "07:10"],
          ["差异预警阈值", fen(100)],
          ["账单保留", "400 天"]
        ])}
        ${table(["对账编号", "渠道", "日期", "状态", "上游笔数", "本地笔数", "差异笔数", "上游总额", "本地总额"], [
          [ID.rec1, "WECHAT_PAY", "2026-08-15", badge("完成", "ok"), "128", "128", "0", fen(412000), fen(412000)]
        ])}
        <p class="hint">对账请求体仅 channelCode + date，比对支付账单与充值订单，不是积分成本核对。</p>
      </section>`;
  }

  function renderInvoices() {
    return pageHead("发票管理", "「已开票」必须关联真实发票号码和实际文件。电子发票供应商未接入时校验会返回明确错误。") +
      tabs(["开票申请", "已开发票", "红冲记录", "开票配置"], 0) +
      table(["申请编号", "用户编号", "关联订单", "可开票金额", "发票类型", "抬头", "税号", "接收方式", "申请时间", "处理状态", "发票号码", "开票时间", "红冲"], [
        [ID.inv1, ID.u1, ID.o1, fen(6800), "电子普票", "个人 / 张*", "—", "w***@mail.com", "08-16 11:02", badge("已受理", "info"), "—", "—", "无"],
        ["01JK3N4P5Q6R7S8T9V0W1X2Y3", ID.u4, ID.o3, fen(3000), "电子普票", "单位 / 某科技*", "9131**********001X", "受控下载", "08-15 16:40", badge("已开票", "ok"), "04403260****1821", "08-15 17:02", "无"]
      ]) +
      `<div class="btn-row">
        <button class="btn btn-primary">受理申请</button>
        <button class="btn btn-ghost">登记真实开票结果</button>
        <button class="btn btn-ghost">登记红冲结果</button>
      </div>
      <section class="panel">
        <header><h2>开票配置版本</h2></header>
        ${flow(["创建草稿", "修改草稿", "校验企业信息/电子发票服务", "发布"], 2)}
        ${kv([["当前模式", "人工开票"], ["电子发票供应商", "未连接 · ELECTRONIC_INVOICE_PROVIDER_NOT_CONNECTED"], ["生效版本", "v2 DRAFT"]])}
      </section>`;
  }

  function renderRequests() {
    return pageHead("用户请求", "受理 → 追加处理记录 → 完成。注销/删除会校验未完成支付、退款、任务和发票。后台不能声称删除 U 盘内容。") +
      filters([
        { type: "select", label: "请求类型", options: ["全部", "账号登录申诉", "账号冻结申诉", "账号注销申请", "云端个人信息查询更正删除", "支付退款积分争议", "发票问题", "U盘授权重新绑定", "其他客户端服务问题"] },
        { type: "select", label: "优先级", options: ["全部", "低", "中", "高"] },
        { type: "select", label: "状态", options: ["全部", "待受理", "处理中", "已完成", "已拒绝"] }
      ]) +
      table(["请求编号", "用户编号", "请求类型", "来源", "优先级", "状态", "提交时间", "最后处理", "处理期限", "关联对象"], [
        [ID.req1, ID.u3, "账号冻结申诉", "客户端", badge("高", "warn"), badge("处理中", "info"), "08-16 09:10", "13:02", "08-18 09:10", "用户 " + ID.u3],
        ["01JM3P4Q5R6S7T8V9W0X1Y2Z3", ID.u1, "U盘授权重新绑定", "客户端", badge("高", "warn"), badge("待受理", "warn"), "08-16 14:05", "—", "08-17 14:05", "绑定 01K456789ABCDEFGHJKMNPQRS"],
        ["01JM4Q5R6S7T8V9W0X1Y2Z34", ID.u4, "发票问题", "邮件", badge("中", "info"), badge("待受理", "warn"), "08-15 19:22", "—", "08-17 19:22", "申请 01JK3N4P5Q6R7S8T9V0W1X2Y3"]
      ]) +
      `<section class="panel">
        <header><h2>处理 ${ID.req1}</h2></header>
        <div class="btn-row">
          <button class="btn btn-primary">受理</button>
          <button class="btn btn-ghost">追加处理记录</button>
          ${confirmBtn("完成（业务校验）", "btn-ghost", { title: "完成用户请求", impact: "后端将检查未完成支付、退款、任务、发票及法定保留记录。不满足会拒绝，没有强制完成接口。", recover: "仅处理云端数据，不删除 U 盘会话与成果。", reason: true })}
        </div>
      </section>`;
  }

  function renderTasks() {
    return pageHead("任务记录", "默认不显示用户完整输入、角色指令和本地文件。状态用查询参数过滤。") +
      `<div class="seg">${["全部任务", "执行中", "已完成", "失败任务", "待结算", "待下载"].map((x, i) => `<button class="seg-btn${i === 0 ? " is-on" : ""}">${x}</button>`).join("")}</div>` +
      filters([
        { label: "任务编号 / 用户 / 上游任务号" },
        { type: "select", label: "助手类型", options: ["全部", "官方", "自定义"] },
        { type: "select", label: "任务类型", options: ["全部", "普通文本", "长文档", "图片理解", "图片生成", "视频生成"] }
      ]) +
      table(["任务编号", "用户", "助手类型", "助手编号", "任务类型", "输入类型", "Skill", "状态", "积分消耗", "上游成本", "模型内部编号", "上游任务号", "耗时", "创建", "完成", "错误", "客户端"], [
        [ID.t1, ID.u1, "官方", ID.asst1, "普通文本", "文本", "—", badge("已完成", "ok"), "126", fen(18), ID.model1, "resp_8f2a", "5.2s", "13:40", "13:44", "—", "1.4.2"],
        [ID.t2, ID.u4, "自定义", "01JQ3S4T5V6W7X8Y9Z0123456", "图片生成", "文本", ID.skill1, badge("待结算", "warn"), "480", "暂不可用", "01JS3V4W5X6Y7Z0123456789A", "img_9921", "18.0s", "11:01", "11:19", "—", "1.4.2"],
        [ID.t3, ID.u3, "官方", ID.asst1, "长文档", "文件", "—", badge("失败", "bad"), "80", fen(0), ID.model1, "—", "2.1s", "08:00", "08:02", "TIMEOUT", "1.3.8"]
      ]) +
      pager(8412, 1, 20) +
      `<section class="panel">
        <header><h2>任务详情 ${ID.t1}</h2></header>
        ${flow(["任务创建", "积分预留", "内容解析", "Skill选择", "模型调用", "结果返回", "客户端处理", "积分结算"], 8)}
        <p class="hint">记录的是创建时的连接 / 模型 / 路由 / 积分规则版本，后续配置变更不改写历史。</p>
        <div class="btn-row">
          <button class="btn btn-ghost">合法重试（Idempotency-Key）</button>
          ${confirmBtn("积分返还", "btn-danger", { title: "任务积分返还", impact: "将产生反向积分流水，可在积分流水追溯。", recover: "流水不可删，只能再记一笔。", reason: true })}
        </div>
      </section>`;
  }

  function renderUsage() {
    return pageHead("用量与成本", "只读真实历史统计。成本有实际 / 估算 / 未知三种口径。已消耗积分折算金额当前为 null。") +
      filters([
        { type: "select", label: "时间范围", options: ["今日", "最近 7 天", "最近 30 天", "本月"] },
        { type: "select", label: "分组维度", options: ["时间", "官方或自定义助手", "官方dong虾", "任务类型", "模型", "成功或失败"] },
        { type: "select", label: "成本口径", options: ["全部", "实际上游成本", "按参考价估算", "未知"] }
      ]) +
      `<div class="metric-grid">
        <article class="metric"><h3>用户积分消耗</h3><strong>${pts(84210)}</strong></article>
        <article class="metric"><h3>已消耗积分折算金额</h3><strong>暂不可用</strong></article>
        <article class="metric"><h3>上游实际成本</h3><strong>${fen(12680)}</strong></article>
        <article class="metric"><h3>单次平均积分</h3><strong>66.6</strong></article>
        <article class="metric"><h3>单次平均成本</h3><strong>${fen(10)}</strong></article>
        <article class="metric"><h3>免费赠送积分占比</h3><strong>18.4%</strong></article>
        <article class="metric"><h3>头像生成成本</h3><strong>${fen(890)}</strong></article>
        <article class="metric"><h3>图片 / 视频成本</h3><strong>${fen(2180)} / ${fen(4080)}</strong></article>
      </div>
      <section class="panel">
        <header><h2>上游用量明细</h2></header>
        ${table(["记录", "任务", "模型", "成本口径", "成功", "输入token", "输出token", "缓存token", "推理token", "上游费用"], [
          ["01JT9V8W7X6Y5Z4A3B2C1D0E", ID.t1, ID.model1, "实际", "是", "1,208", "416", "暂不可用", "暂不可用", fen(18)],
          ["01JT8U7V6W5X4Y3Z2A1B0C9D", ID.t2, "01JS3V4W5X6Y7Z0123456789A", "未知", "是", "暂不可用", "暂不可用", "暂不可用", "暂不可用", "暂不可用"]
        ])}
        <p class="hint">不根据账户余额变化反推 token 或精确成本。成本参考价在 AI 服务配置维护。</p>
      </section>`;
  }

  function renderAudit() {
    return pageHead("积分成本核对", "本页回答用户积分、AI 任务和上游扣费是否一致。") +
      `<section class="panel alert-panel">
        <h2>后端接口缺失</h2>
        <p>当前没有任何 <code>/api/admin/v1/point-cost-audits</code> 一类接口。同路径下的 <code>/reconciliations</code> 只对账支付渠道账单与充值订单，不能当作本页数据源。</p>
        <p>按《06-接口缺口与注意事项》，不要用浏览器拼接积分流水、AI 任务和上游用量列表得出对账结论：分页边界、时区归日和并发写入会导致错误结果。</p>
        <p>待后端补齐后，本页将提供：按天核对结果、差异明细、指定日期重新对账、单条差异处理记录。</p>
      </section>
      <section class="panel">
        <header><h2>设计中的核对关系（不可操作）</h2></header>
        ${flow(["用户积分流水", "AI 任务结算记录", "上游 AI 服务扣费记录"], 0)}
        <ul class="list">
          <li>用户已扣积分，上游无消耗</li>
          <li>上游有消耗，用户未扣积分</li>
          <li>任务失败但积分未返还</li>
          <li>上游重复扣费 / 同一任务重复结算</li>
          <li>金额不一致 / 任务完成仍处于积分预留</li>
        </ul>
        <button class="btn btn-ghost" disabled>按天重新对账（接口未就绪）</button>
      </section>`;
  }

  function renderMonitor() {
    return pageHead("AI服务监控", "回答现在各个连接账号能不能用。修改 Key 和场景路由请到产品配置 → AI 服务配置。") +
      tabs(["运行概况", "连接配置", "余额与预警", "同步记录", "配置版本"], 0) +
      table(["连接名称", "接口协议", "当前余额", "今日消耗", "本月消耗", "最近同步", "接口状态", "平均响应", "错误率", "预计可用", "预警值"], [
        ["主文本服务", "OPENAI_COMPATIBLE", "USD 186.40", "USD 9.12", "USD 142.00", "14:28", badge("可用", "ok"), "812ms", "0.6%", "4 天", "USD 50"],
        ["图片生成", "供应商专用", "CNY 920.00", "CNY 21.80", "CNY 310.00", "14:20", badge("可用", "ok"), "1.4s", "1.1%", "18 天", "CNY 100"],
        ["视频生成", "OPENAI_COMPATIBLE", "USD 40.15", "USD 6.02", "USD 88.40", "13:55", badge("偏低", "warn"), "2.1s", "2.4%", "3 天", "USD 40"]
      ]) +
      `<div class="btn-row"><button class="btn btn-primary">同步余额 / 模型 / 用量</button>
      <button class="btn btn-ghost" data-go="aisvc">前往 AI 服务配置</button></div>
      <p class="hint">余额不合成总额。synchronize 会真实调用上游，不能用随机余额占位。API Key 不在本页展示。</p>`;
  }

  function renderOfficial() {
    return pageHead("官方dong虾", "管理官方十只系统助手与客户端配置清单。官方助手使用内置 Skill，没有「允许安装大厅 Skill」开关。") +
      table(["编号", "名称", "岗位文案", "状态", "内置Skill", "场景路由", "积分规则", "使用人数", "成功率", "排序"], [
        [ID.asst1, "dong办公", "处理文档、纪要和待办", badge("已启用", "ok"), "oa-core@3", "v8", "v4", "3,842", "98.1%", "1"],
        ["01JQ3S4T5V6W7X8Y9Z0123457", "dong写作", "起草与润色", badge("已启用", "ok"), "write@2", "v8", "v4", "3,201", "97.6%", "2"],
        ["01JQ4T5V6W7X8Y9Z012345678", "dong研究", "检索与归纳", badge("已启用", "ok"), "research@2", "v8", "v4", "2,774", "96.8%", "3"],
        ["01JQ5V6W7X8Y9Z0123456789A", "dong设计", "图像方案", badge("维护中", "warn"), "design@1", "v7", "v4", "1,988", "95.4%", "4"]
      ]) +
      `<div class="split">
        <section class="panel">
          <header><h2>客户端资源下发</h2></header>
          ${kv([["配置清单版本", "manifest v14"], ["灰度", "10% 用户"], ["头像资源版本", "r22"], ["排序", "决定客户端助手栏顺序"]])}
          <div class="btn-row">
            <button class="btn btn-primary">发布配置清单</button>
            ${confirmBtn("回滚上一版清单", "btn-ghost", { title: "回滚官方配置清单", impact: "只能回退一版。客户端将按上一版本拉取头像与文案。", recover: "可再次发布新清单。需 Idempotency-Key。", reason: true })}
          </div>
        </section>
        <section class="panel">
          <header><h2>dong设计 配置</h2></header>
          ${flow(["创建/修改草稿", "上传头像（乐观锁 version）", "发布官方配置"], 1)}
          ${confirmBtn("停用官方dong虾", "btn-danger", { title: "停用官方 dong虾", impact: "当前使用人数 1,988。历史会话仍可查看，但不再出现在新建会话列表。", recover: "重新发布启用配置后可回到可选列表。", reason: true })}
        </section>
      </div>`;
  }

  function renderAvatars() {
    return pageHead("用户头像库", "供注册资料、个人头像和自定义 dong虾选择。审核驳回立即失效，已使用用户回退默认头像。") +
      tabs(["头像资源", "分组排序", "审核队列", "上传限制"], 0) +
      `<div class="card-grid avatar-grid">
        ${["办公", "海洋", "几何", "默认"].map((g, i) => `<article class="card"><div class="avatar-ph">${g}</div><h3>${g}组 #${i + 1}</h3><p>启用 · 排序 ${i + 1} · 资源 r1${i}</p></article>`).join("")}
      </div>
      <section class="panel">
        <header><h2>用户上传审核</h2></header>
        ${table(["审核编号", "用户", "状态", "提交时间", "操作"], [
          ["01K56789ABCDEFGHJKMNPQRST", ID.u4, badge("待审", "warn"), "08-16 12:18", `<button class="btn btn-primary">通过</button> ${confirmBtn("驳回", "btn-ghost", { title: "驳回头像", impact: "头像立即失效，已使用该头像的用户回退默认头像。", recover: "用户需重新上传。", reason: true })}`],
          ["01K6789ABCDEFGHJKMNPQRSTV", ID.u2, badge("通过", "ok"), "08-15 09:40", "—"]
        ])}
      </section>
      <section class="panel">${kv([["允许类型", "从 settings 读取，不硬编码"], ["最大边长", "1024px"], ["最大体积", "512 KB"], ["资源版本", "avatar-lib r9"]])}</section>`;
  }

  function renderCustom() {
    return pageHead("自定义dong虾运营", "只做运营统计和创建向导配置。不展示完整角色指令、创建访谈、本地头像和 U 盘配置。") +
      `<div class="metric-grid">
        <article class="metric"><h3>自定义总数</h3><strong>4,186</strong></article>
        <article class="metric"><h3>创建用户数</h3><strong>2,041</strong></article>
        <article class="metric"><h3>今日创建</h3><strong>27</strong></article>
        <article class="metric"><h3>向导开始 / 完成率</h3><strong>38 / 71.4%</strong></article>
        <article class="metric"><h3>平均安装 Skill</h3><strong>2.1</strong></article>
        <article class="metric"><h3>无 Skill 助手</h3><strong>640</strong></article>
        <article class="metric"><h3>活跃助手</h3><strong>1,572</strong></article>
        <article class="metric"><h3>头像生成成功/成本</h3><strong>94.2% / ${fen(890)}</strong></article>
      </div>
      <section class="panel">
        <header><h2>创建向导配置</h2></header>
        ${kv([
          ["创建功能开放", "是"],
          ["名称规则", "必须以 dong 为前缀 · 2–16 字"],
          ["每用户数量上限", "8"],
          ["单次头像候选", "4"],
          ["免费重生成次数", "2"],
          ["向导模型", "引用场景路由：自定义创建向导"],
          ["角色指令长度", "4000"],
          ["名称过滤", "违法 / 冒充官方 / 误导"]
        ])}
        ${confirmBtn("降低每用户助手上限", "btn-danger", { title: "修改自定义助手创建限制", impact: "降低上限后，已超限用户不能再新建，已有助手保留。", recover: "可再次调高上限并发布。", reason: true })}
      </section>`;
  }

  function renderSkills() {
    return pageHead("Skill大厅管理", "Skill 仅供用户自定义 dong虾安装，不能装到官方 dong虾。第一版只发布平台审核并签名的 Skill。") +
      tabs(["Skill列表", "分类与标签", "版本管理", "发布记录", "下架记录", "安全与权限"], 0) +
      table(["Skill编号", "名称", "分类", "发布者", "当前版本", "状态", "安装人数", "安装次数", "活跃使用", "成功率", "平均成本", "权限等级", "最近更新"], [
        [ID.skill1, "表格清洗", "办公", "dongclaw", "1.3.0", badge("已发布", "ok"), "1,204", "2,881", "640", "96.2%", fen(12), "标准", "08-10"],
        ["01JP3R4S5T6V7W8X9Y0Z12345", "会议纪要", "办公", "dongclaw", "2.0.1", badge("已暂停", "warn"), "880", "1,540", "210", "94.1%", fen(18), "需网络", "08-12"],
        ["01JP4S5T6V7W8X9Y0Z1234567", "本地脚本助手", "工具", "dongclaw", "0.9.0", badge("待发布", "neutral"), "0", "0", "0", "—", "—", "执行本地代码", "08-16"]
      ]) +
      `<section class="panel">
        <header><h2>表格清洗 1.3.0</h2></header>
        ${kv([
          ["适用场景", "表格去重、列映射"],
          ["输入 / 输出", "xlsx, csv / xlsx"],
          ["所需本地工具", "spreadsheet-kit"],
          ["访问网络", "否"],
          ["执行本地代码", "否"],
          ["高成本模型", "否"],
          ["依赖 / 冲突", "无 / 无"],
          ["最低客户端", "1.3.0"],
          ["包摘要 / 签名", "sha256:9f2a… / 已签名"]
        ])}
        ${flow(["创建记录", "登记新版本", "结构与签名检查", "发布"], 4)}
        <div class="btn-row">
          ${confirmBtn("暂停新安装", "btn-ghost", { title: "暂停 Skill 新安装", impact: "已安装用户不受影响，新的自定义 dong虾不能再安装该 Skill。", recover: "可重新发布。", reason: true })}
          ${confirmBtn("下架 Skill", "btn-danger", { title: "下架 Skill", impact: "影响范围大于暂停，大厅不再展示。后端无独立撤销版本接口，安全问题用暂停或下架处理。", recover: "需重新发布新版本。", reason: true })}
        </div>
      </section>`;
  }

  function renderAiSvc() {
    return pageHead("AI服务配置", "按连接账号 → 模型目录 → 场景路由 → 积分规则顺序配置。成本参考价单独维护，不要和积分规则一起提交。") +
      tabs(["连接账号", "模型目录", "场景路由", "积分规则", "成本参考价"], 0) +
      `<section class="panel">
        <header><h2>连接账号</h2></header>
        ${table(["名称", "协议", "基础地址", "账户标识", "API Key", "超时", "并发", "余额查询", "返回用量", "状态", "版本"], [
          ["主文本服务", "OPENAI_COMPATIBLE", "https://api.example/v1", "org_main", "已配置 · " + ID.cred1 + " · 08-01 校验通过", "30s", "16", "是", "是", badge("ACTIVE", "ok"), "v7"],
          ["图片生成", "供应商专用", "https://img.example", "proj_img", "已配置 · 不可回读", "60s", "4", "是", "否", badge("READY_TO_PUBLISH", "info"), "v3 草稿"]
        ])}
        ${flow(["创建草稿", "修改草稿", "真实校验鉴权/协议/最小能力", "发布", "停用", "历史版本恢复"], 3)}
        ${confirmBtn("停用连接", "btn-danger", { title: "停用 AI 连接", impact: "若这是文本推理唯一可用连接，普通文本、长文档、官方默认文本任务将不可用。", recover: "可 restore-as-draft 后重新校验发布。", reason: true })}
      </section>
      <section class="panel">
        <header><h2>模型目录</h2></header>
        ${table(["内部编号", "识别名称", "所属连接", "API 模型标识", "能力", "输入", "输出", "流式/工具/结构化", "限制", "允许新路由", "最近测试"], [
          [ID.model1, "DeepSeek 主推理", "主文本服务", "deepseek-chat", "文本推理", "文本", "文本", "是/是/是", "128k", "是", "通过 08-16"],
          ["01JS3V4W5X6Y7Z0123456789A", "图片生成主模型", "图片生成", "img-pro", "图片生成", "文本", "图片", "否/否/否", "1024px", "否", "待测"]
        ])}
        ${confirmBtn("停用模型", "btn-ghost", { title: "停用模型", impact: "只影响新任务路由，执行中任务不受影响。", recover: "可再次 enable。", reason: true })}
      </section>
      <section class="panel">
        <header><h2>场景路由</h2></header>
        ${table(["场景", "主模型", "备用顺序", "触发备用", "超时/重试/最大调用", "版本"], [
          ["普通文本推理", "DeepSeek 主推理", "GLM 备用", "TIMEOUT, 5xx", "30s / 1 / 2", "v8 已发布"],
          ["图片理解", "视觉读图 → 文本推理", "—", "VISION_FAIL", "45s / 1 / 2", "v8"],
          ["图片生成", "文本整理参数 → 图片模型", "—", "MEDIA_FAIL", "60s / 0 / 1", "v3 草稿"],
          ["自定义创建向导", "DeepSeek 主推理", "—", "—", "45s / 1 / 2", "v8"]
        ])}
        <p class="hint">图片理解是两段式；生成类是文本整理参数再调媒体模型。不能在请求时临时选模型。本资源无 restore-as-draft。</p>
      </section>
      <section class="panel">
        <header><h2>积分规则 v4</h2></header>
        ${table(["场景", "积分", "返还", "备用是否重复收费"], [
          ["普通文本", "按量，最低 8", "失败/取消/超时返还预留", "否"],
          ["长文档", "最低 40", "失败返还", "否"],
          ["图片理解", "60", "失败返还", "否"],
          ["图片 / 头像生成", "200 / 80", "失败返还", "否"],
          ["视频生成", "按秒 30，最低 300", "失败返还未完成部分", "否"],
          ["Skill 附加", "+12 起", "随主任务", "否"]
        ])}
        ${confirmBtn("发布新积分规则", "btn-danger", { title: "修改已生效积分规则", impact: "仅影响发布后新建任务。历史任务保留创建时规则版本。", recover: "只能再发新版本，无 restore-as-draft。", reason: true })}
      </section>
      <section class="panel">
        <header><h2>成本参考价</h2></header>
        <p>用于上游只返回 token/用量时估算平台成本，不是用户扣费标准。</p>
        ${table(["版本", "状态", "文本输入/千token", "文本输出/千token", "图片/次", "视频/秒"], [
          [ID.price1 + " v2", badge("已发布", "ok"), fen(2), fen(8), fen(12), fen(40)],
          ["v3", badge("草稿", "neutral"), fen(2), fen(7), fen(11), fen(38)]
        ])}
      </section>`;
  }

  function renderChannels() {
    return pageHead("手机聊天渠道", "配置官方 Chatbot。无平台安装授权二维码、组织扫码或客户自建应用接入。管理员不能手工绑定。") +
      tabs(["渠道总览", "飞书", "钉钉", "QQ", "微信公众号/服务号", "企业微信", "用户绑定", "任务记录", "配置版本"], 0) +
      table(["渠道", "环境", "非敏感标识", "凭据", "回调地址", "私聊/群聊", "启用", "最近校验", "最近收/发", "在线客户端", "版本"], [
        ["飞书", "生产", "cli_****21", "已配置 · 不可回读", "只读 · /channel-gateway/feishu", "两者", badge("ACTIVE", "ok"), "通过 08-16", "14:01 / 14:01", "312", "v5"],
        ["钉钉", "生产", "ding****09", "已配置", "只读", "私聊", badge("ACTIVE", "ok"), "通过 08-15", "13:40 / 13:41", "198", "v4"],
        ["QQ", "沙箱", "app_****77", "已配置", "只读", "私聊", badge("DRAFT", "neutral"), "未发布", "—", "0", "v1"],
        ["微信公众号", "生产", "wx****88", "已配置", "只读", "私聊", badge("ACTIVE", "ok"), "通过 08-14", "12:18 / 12:18", "640", "v6"],
        ["企业微信", "生产", "ww****03", "已配置", "只读", "两者", badge("DISABLED", "bad"), "停用", "—", "0", "v3"]
      ]) +
      `<section class="panel">
        <header><h2>脱敏用户绑定</h2></header>
        ${table(["绑定编号", "用户", "平台", "平台身份", "状态", "绑定时间", "最后使用", "风险"], [
          [ID.bind1, ID.u1, "飞书", "u_****k2", badge("已绑定", "ok"), "07-02", "08-16 14:01", "正常"]
        ])}
        ${confirmBtn("因安全原因撤销绑定", "btn-danger", { title: "撤销渠道绑定", impact: "用户需在客户端重新扫一次性二维码。管理员不能按昵称手工绑定。", recover: "用户可再次绑定。", reason: true })}
      </section>
      <section class="panel">
        <header><h2>手机任务元数据</h2></header>
        ${table(["任务编号", "助手类型", "状态", "积分", "耗时", "错误"], [
          ["01JY9Z8A7B6C5D4E3F2G1H0J", "官方", badge("已完成", "ok"), "42", "7.1s", "—"]
        ])}
        <p class="hint">不返回聊天正文和附件。测试发送会真实发到登记会话。</p>
        ${confirmBtn("停用仍有绑定的渠道", "btn-danger", { title: "停用手机聊天渠道", impact: "飞书当前绑定用户 1,086，停用后无法收发任务。", recover: "重新发布渠道配置。", reason: true })}
      </section>`;
  }

  function renderReleases() {
    return pageHead("客户端版本", "发布顺序：创建 → 登记更新包 → verify 摘要和签名 → publish。回退需发布新版本记录。") +
      table(["版本号", "发布渠道", "发布时间", "最低兼容", "强制更新", "包大小", "摘要", "签名", "使用人数", "崩溃率", "任务失败率", "状态"], [
        ["1.4.2", "稳定", "2026-08-10", "1.3.0", "否", "86.4 MB", "sha256:aa12…", badge("已验证", "ok"), "9,840", "0.18%", "2.1%", badge("已发布", "ok")],
        ["1.4.3-rc", "灰度", "—", "1.3.0", "否", "86.9 MB", "sha256:bb90…", badge("待验证", "warn"), "0", "—", "—", badge("草稿", "neutral")]
      ]) +
      `${flow(["创建版本", "登记更新包", "验证摘要和签名", "发布"], 2)}
      <p>需同时声明可兼容的官方 Skill 版本与大厅包格式版本：Skill 3.x / hall-format 2。</p>
      <div class="btn-row">
        <button class="btn btn-primary">验证更新包</button>
        ${confirmBtn("发布并设置强制更新", "btn-danger", { title: "强制客户端更新", impact: "低于最低版本的约 612 名用户必须更新后才能继续任务。", recover: "只能再发布新版本调整策略，无独立回退接口。", reason: true })}
        <button class="btn btn-ghost">暂停发布</button>
      </div>`;
  }

  function renderLegal() {
    return pageHead("协议与公告", "已生效且被用户确认的协议不能直接修改。发布需重新确认的协议属于危险操作。") +
      tabs(["用户协议", "隐私政策", "充值与退款规则", "客户端公告", "维护通知", "发布记录"], 0) +
      table(["文档类型", "版本号", "标题", "摘要", "生效时间", "需重新确认", "适用客户端", "状态"], [
        ["用户协议", "2026.08", "dongclaw 用户协议", "补充手机渠道数据路径说明", "2026-08-20", "是", "≥1.3.0", badge("待发布", "warn")],
        ["隐私政策", "2026.06", "隐私政策", "U 盘本地存储说明", "2026-06-01", "否", "全部", badge("已生效", "ok")],
        ["充值与退款规则", "2026.07", "充值退款", "到账与红冲", "2026-07-01", "否", "全部", badge("已生效", "ok")]
      ]) +
      `${confirmBtn("发布需重新确认的协议", "btn-danger", { title: "发布协议版本", impact: "预计触达用户 12,486，客户端将要求重新确认后才能继续使用。旧确认记录保留。", recover: "新版本生效后旧版变为已替代，不能直接改已生效正文。", reason: true })}
      <section class="panel">
        <header><h2>客户端公告</h2></header>
        ${table(["标题", "类型", "展示范围", "开始/结束", "需确认", "适用版本", "状态", "预计触达"], [
          ["1.4.2 更新说明", "产品公告", "全部用户", "08-10 / 08-31", "否", "≥1.4.0", badge("已发布", "ok"), "9,840"],
          ["8/18 凌晨维护", "维护通知", "全部用户", "08-18 01:00 / 03:00", "是", "全部", badge("草稿", "neutral"), "12,486"]
        ])}
      </section>`;
  }

  function renderAuthCfg() {
    return pageHead("账号与登录", "配置的是客户端个人用户注册登录，不影响管理员后台登录。提交时是一份完整草稿。") +
      tabs(["服务开关", "登录方式", "微信扫码登录", "账号绑定与合并", "会话安全", "配置版本"], 0) +
      `<div class="split">
        <section class="panel">
          ${kv([
            ["允许新用户注册", "是"],
            ["允许已有用户登录", "是"],
            ["注册关闭提示", "系统维护中，请稍后再试"],
            ["维护模式", "否"],
            ["短信登录", "已启用 · 依赖短信模板可用"],
            ["微信扫码登录", "已启用 · 回调已校验"],
            ["默认方式", "短信验证码"],
            ["允许切换方式", "是"],
            ["未注册手机自动注册", "是"],
            ["微信首次自动建号", "是"],
            ["必须确认协议", "用户协议 2026.06 / 隐私政策 2026.06"]
          ])}
        </section>
        <section class="panel">
          ${kv([
            ["微信 AppID", "wx********a1"],
            ["AppSecret", "已配置 · 不可回读"],
            ["授权作用域", "snsapi_login"],
            ["登录回调地址", "只读 · 后端生成"],
            ["回调域名校验", "已通过"],
            ["二维码有效时间", "120s"],
            ["轮询 / 最长等待", "2s / 120s"],
            ["首次登录绑手机", "是"]
          ])}
          ${flow(["创建草稿", "修改草稿", "校验短信模板与微信回调", "发布", "历史版本恢复"], 3)}
        </section>
      </div>
      <section class="panel">
        <header><h2>会话安全</h2></header>
        ${kv([["Access / Refresh", "2h / 30d"], ["活跃客户端数", "2"], ["新设备提醒", "是"], ["长期未使用失效", "45 天"], ["验证码失败锁定", "5 次 / 15 分钟"], ["冻结后会话", "立即失效"]])}
        ${confirmBtn("关闭用户登录", "btn-danger", { title: "关闭用户登录", impact: "当前在线用户 1,186，执行中任务 42，影响客户端 1.3.x–1.4.2。管理员后台登录不受影响。", recover: "发布恢复登录的新配置。停用最后一个可用登录方式同样需确认。", reason: true })}
      </section>`;
  }

  function renderMessages() {
    return pageHead("消息与验证码", "发送测试会调用真实供应商并产生费用。验证码频率规则在安全与风控。第一版无邮箱登录选项。") +
      tabs(["通道总览", "短信供应商", "短信签名与模板", "邮件通道", "发送记录", "频率与费用", "配置版本"], 0) +
      table(["通道", "标识", "Secret", "签名/用途", "启用", "最近校验", "今日发送", "成功率", "估算费用"], [
        ["短信 · 阿里云", "LTAI****92", "已配置 · 不可回读", "dongclaw / 登录验证码 SMS_***01", badge("ACTIVE", "ok"), "通过", "640", "99.1%", fen(1920)],
        ["邮件 · SMTP", "notify@dongclaw", "已配置", "告警与安全提醒（非登录）", badge("ACTIVE", "ok"), "通过", "18", "100%", "—"]
      ]) +
      table(["模板", "用途", "审核状态"], [
        ["SMS_***01", "登录验证码", badge("通过", "ok")],
        ["SMS_***02", "绑定手机号", badge("通过", "ok")],
        ["SMS_***03", "安全提醒", badge("通过", "ok")]
      ]) +
      `${confirmBtn("真实测试发送", "btn-ghost", { title: "向登记测试号码发送", impact: "将调用真实供应商并产生费用，仅允许已登记管理员测试号码。失败不得显示成功，不得伪造验证码。", recover: "可查看发送记录。", reason: true })}
      ${confirmBtn("更换短信供应商或模板", "btn-danger", { title: "更换短信供应商或验证码模板", impact: "可能中断客户端短信登录，直到新配置校验发布。", recover: "可发布回上一可用草稿（本资源无 restore-as-draft，需重填）。", reason: true })}
      <section class="panel">
        <header><h2>发送记录</h2></header>
        ${table(["时间", "通道", "目标", "模板", "结果", "供应商原因"], [
          ["14:12", "短信", "138****0010（测试号）", "SMS_***01", badge("成功", "ok"), "—"],
          ["09:20", "短信", "159****8841", "SMS_***01", badge("失败", "bad"), "MOBILE_IN_BLACK"]
        ])}
      </section>`;
  }

  function renderSecurity() {
    return pageHead("安全与风控", "凭据只展示元数据。验证码 / 支付 / IP 设备风险都来自 risk-events，按类型过滤。") +
      tabs(["安全策略", "登录事件", "验证码风险", "支付风险", "IP与设备限制", "安全凭据状态"], 0) +
      `<section class="panel">
        ${kv([
          ["后台允许 IP", "203.0.113.0/24"],
          ["管理员密码 / 双重验证要求", "强密码 · 建议开启（本人绑定接口缺失）"],
          ["高风险操作再验证", "10 分钟"],
          ["登录/验证码/支付/退款频率", "见策略 v6"],
          ["支付金额预警", fen(500000)],
          ["退款金额预警", fen(200000)],
          ["安全事件保留", "180 天"]
        ])}
        ${confirmBtn("发布风控阈值变更", "btn-danger", { title: "修改登录、验证码、支付和退款风控阈值", impact: "可能立即导致部分用户验证码或支付被拦截。", recover: "再发新策略版本。无 restore-as-draft。", reason: true })}
      </section>
      ${table(["时间", "主体", "事件", "IP", "设备", "结果"], [
        ["14:20", "管理员 " + ID.admin, "后台登录", "203.0.113.10", "Chrome / Win", badge("成功", "ok")],
        ["13:01", ID.u1, "短信登录", "198.51.100.22", "Client 1.4.2", badge("成功", "ok")],
        ["12:44", ID.u3, "验证码失败超限", "203.0.113.88", "—", badge("锁定", "bad")]
      ])}
      <section class="panel">
        <header><h2>安全凭据</h2></header>
        ${table(["凭据编号", "用途", "已配置", "更新时间", "到期", "最后校验"], [
          [ID.cred1, "微信支付商户私钥", "是", "2026-08-01", "2027-03-01", "通过"],
          ["01K2B3C4D5E6F7G8HJKMNPQRS", "微信支付 APIv3", "是", "2026-08-01", "—", "通过"],
          ["01K3C4D5E6F7G8HJKMNPQRSTV", "主文本 API Key", "是", "2026-07-20", "—", "通过"]
        ])}
        <p class="hint">没有读取密钥明文的入口。轮换是建立新版本，不是覆盖。</p>
        ${confirmBtn("轮换凭据", "btn-danger", { title: "更换安全凭据", impact: "支付或 AI 调用在新版本发布前可能失败。相关业务配置需引用新凭据编号。", recover: "旧凭据保留记录，可再指向历史引用。", reason: true })}
      </section>`;
  }

  function renderSysStatus() {
    const rows = [
      ["后端 API", "正常", "14:32:01", "18ms", "14:32:01", "0", "—"],
      ["MySQL", "正常", "14:32:01", "4ms", "14:32:01", "0", "—"],
      ["主文本连接", "正常", "14:28:12", "812ms", "14:28:12", "0", "—"],
      ["图片生成模型", "正常", "14:20:08", "1.4s", "14:20:08", "0", "—"],
      ["视频生成模型", "降级", "13:55:40", "2.1s", "13:55:40", "2", "—"],
      ["支付回调", "异常", "13:08:21", "—", "12:47:10", "3", ID.ex1],
      ["短信服务", "正常", "14:12:00", "220ms", "14:12:00", "0", "—"],
      ["微信登录回调", "正常", "14:01:11", "140ms", "14:01:11", "0", "—"],
      ["微信支付", "正常", "10:13:22", "260ms", "10:13:22", "0", "—"],
      ["支付宝", "异常", "12:47:03", "—", "12:47:03", "1", ID.o2],
      ["手机聊天接入", "正常", "14:01:09", "90ms", "14:01:09", "0", "—"],
      ["Skill 大厅", "正常", "14:30:00", "12ms", "14:30:00", "0", "—"],
      ["客户端版本服务", "正常", "14:30:00", "9ms", "14:30:00", "0", "—"]
    ];
    return pageHead("系统状态", "只读取真实健康检查。接口未返回的依赖项视为未知，不能默认正常。数据时间 2026-08-16 14:32:01。") +
      table(["依赖项", "状态", "最近检测", "耗时", "最近成功", "连续失败", "关联异常"], rows.map((r) => {
        const st = r[1] === "正常" ? badge(r[1], "ok") : r[1] === "降级" ? badge(r[1], "warn") : badge(r[1], "bad");
        return [r[0], st, r[2], r[3], r[4], r[5], r[6]];
      })) +
      kv([["最近错误数量", "4"], ["当前后端版本", "2026.08.16+210"]]);
  }

  function renderOpLogs() {
    return pageHead("操作记录", "仅查询。由后端在执行操作时自动写入，前端不能主动上报。") +
      filters([
        { label: "对象 / 追踪编号" },
        { type: "select", label: "操作类型", options: ["全部", "调整积分", "冻结用户", "U盘授权", "退款", "套餐", "积分规则", "场景路由", "官方dong虾", "Skill", "客户端版本", "登录方式", "支付渠道", "聊天渠道", "协议公告"] }
      ]) +
      table(["操作时间", "操作对象", "修改前", "修改后", "原因", "登录 IP", "结果", "追踪编号", "配置版本"], [
        ["08-16 13:20", "异常 " + ID.ex1, "OPEN", "PROCESSING", "核对渠道账单", "203.0.113.10", badge("成功", "ok"), "trc_9a21ff", "—"],
        ["08-16 10:40", "用户 " + ID.u3, "正常", "冻结", "冻结申诉核实中", "203.0.113.10", badge("成功", "ok"), "trc_88c100", "—"],
        ["08-15 18:02", "支付配置 WECHAT", "v11 ACTIVE", "v12 ACTIVE", "轮换平台证书", "203.0.113.10", badge("成功", "ok"), "trc_71ab02", "v12"],
        ["08-15 11:16", "Skill " + ID.skill1, "已发布", "已暂停", "失败率观察", "203.0.113.10", badge("成功", "ok"), "trc_60ee11", "1.3.0"]
      ]) +
      pager(1288, 1, 20);
  }

  function renderSettings() {
    return pageHead("基础设置", "低风险配置。capabilities 只说明域是否已有生效配置，不控制导航显隐。") +
      `<section class="panel">
        ${kv([
          ["后台时区", "Asia/Shanghai"],
          ["默认查询时间范围", "最近 7 天"],
          ["默认分页大小", "20"],
          ["数据导出限制", "后端暂无导出接口，界面不提供假导出"],
          ["用户信息脱敏", "手机保留前 3 后 4，邮箱保留首尾"],
          ["日志保留天数", "180"],
          ["客户端帮助地址", "https://help.dongclaw.example"],
          ["客服联系方式", "400-000-0000"],
          ["业务联系邮箱", "ops@dongclaw.example"],
          ["管理员告警接收", "短信 + 邮件"],
          ["维护提示文案", "系统维护中，请稍后重试"],
          ["有效授权设备上限", "1"]
        ])}
        <button class="btn btn-primary">保存基础设置</button>
      </section>
      <section class="panel">
        <header><h2>能力与字典</h2></header>
        <p>capabilities：支付 2 个生效渠道、短信已生效、微信登录已生效。全新部署全为 false 时仍显示全部 27 个菜单。</p>
        <p>dictionaries 现有：USER_STATUS、DEVICE_BINDING_STATUS、AI_TASK_STATUS、RECHARGE_ORDER_STATUS、WECHAT_LOGIN_STATUS。其余状态使用集中标签映射。</p>
      </section>`;
  }

  const RENDERERS = {
    dashboard: renderDashboard,
    exceptions: renderExceptions,
    users: renderUsers,
    "user-detail": renderUserDetail,
    orders: renderOrders,
    "order-detail": renderOrderDetail,
    "exception-detail": renderExceptions,
    points: renderPoints,
    packages: renderPackages,
    payments: renderPayments,
    invoices: renderInvoices,
    requests: renderRequests,
    tasks: renderTasks,
    usage: renderUsage,
    audit: renderAudit,
    monitor: renderMonitor,
    official: renderOfficial,
    avatars: renderAvatars,
    custom: renderCustom,
    skills: renderSkills,
    aisvc: renderAiSvc,
    channels: renderChannels,
    releases: renderReleases,
    legal: renderLegal,
    authcfg: renderAuthCfg,
    messages: renderMessages,
    security: renderSecurity,
    sysstatus: renderSysStatus,
    oplogs: renderOpLogs,
    settings: renderSettings
  };

  global.DongclawDemo = { NAV, PAGE_META, RENDERERS, ID };
})(window);
