const fs = require("fs");
const path = require("path");
const themes = require("./themes");
const core = fs.readFileSync(path.join(__dirname, "core.js"), "utf8");

const shellJs = `
(function () {
  const { NAV, PAGE_META, RENDERERS } = window.DongclawDemo;
  const state = {
    authed: false,
    page: "dashboard",
    open: { data: true, billing: true, aiops: true, product: true, system: true },
    menu: false,
    confirm: null
  };

  const app = document.getElementById("app");

  function el(html) {
    const t = document.createElement("template");
    t.innerHTML = html.trim();
    return t.content;
  }

  function toast(msg) {
    const n = document.getElementById("toast");
    n.textContent = msg;
    n.style.display = "block";
    setTimeout(() => { n.style.display = "none"; }, 2200);
  }

  function findPage(id) {
    for (const g of NAV) {
      if (g.items.some((i) => i.id === id)) return { group: g, id };
    }
    return null;
  }

  function renderLogin() {
    return \`
      <div class="login">
        <aside class="login-aside"><img src="../assets/logo.png" alt="dongclaw"></aside>
        <section class="login-panel">
          <div class="brand"><img src="../assets/logo.png" alt=""><span class="brand-name">dongclaw</span></div>
          <h1>管理员登录</h1>
          <p class="lead">后台登录与客户端用户登录相互独立。第一版仅唯一管理员。</p>
          <form id="login-form">
            <label>账户</label>
            <input name="account" value="admin" autocomplete="username">
            <label>密码</label>
            <input name="password" type="password" value="********" autocomplete="current-password">
            <button class="btn btn-primary" type="submit">登录</button>
          </form>
        </section>
      </div>\`;
  }

  function renderNav() {
    return NAV.map((g) => \`
      <div class="nav-g \${state.open[g.key] ? "" : "collapsed"}" data-group="\${g.key}">
        <button type="button" data-toggle="\${g.key}">\${g.name}<span>\${state.open[g.key] ? "−" : "+"}</span></button>
        <ul>\${g.items.map((it) => \`<li><a href="#\${it.id}" data-nav="\${it.id}" class="\${highlightNav(state.page) === it.id ? "is-on" : ""}">\${it.name}</a></li>\`).join("")}</ul>
      </div>\`).join("");
  }

  function highlightNav(page) {
    const meta = PAGE_META[page];
    if (meta) return page;
    if (page === "user-detail") return "users";
    if (page === "order-detail") return "orders";
    if (page === "exception-detail") return "exceptions";
    return page;
  }

  function renderShell() {
    const navPage = highlightNav(state.page);
    const meta = PAGE_META[navPage] || { group: "数据中心", name: "经营仪表盘" };
    const renderer = RENDERERS[state.page] || RENDERERS.dashboard;
    return \`
      <div class="shell">
        <aside class="sidebar">
          <div class="side-brand"><img src="../assets/logo.png" alt="dongclaw"><span class="brand-name">dongclaw</span></div>
          <nav class="nav">\${renderNav()}</nav>
          <div class="side-foot"><span>admin-ui 0.1.0 · 后端已连接 · 2026.08.16+210</span></div>
        </aside>
        <header class="topbar">
          <button class="icon-btn" id="collapse-nav" type="button">☰</button>
          <div class="crumb">\${meta.group} / \${meta.name}</div>
          <input class="search" placeholder="用户编号 / 手机或邮箱 / 订单号 / 流水号 / 任务编号 / 上游任务号 / Skill">
          <div class="top-meta">今日 · 刷新 14:32</div>
          <button class="icon-btn" data-go="exceptions" type="button">异常 3</button>
          <div class="admin-wrap">
            <button class="icon-btn" id="admin-btn" type="button">林管理员 ▾</button>
            <div class="admin-menu \${state.menu ? "open" : ""}" id="admin-menu">
              <div class="item">账户信息 · 林管理员<br><span class="mono">01J8K3M7N2P4Q5R6S7T8V9W0X</span></div>
              <button type="button" data-admin="password">修改密码 <span class="tag">未就绪</span></button>
              <button type="button" data-admin="mfa">双重验证 <span class="tag">未就绪</span></button>
              <button type="button" data-admin="logs">登录记录</button>
              <button type="button" data-admin="logout-others">退出其他登录</button>
              <button type="button" data-admin="logout">退出登录</button>
            </div>
          </div>
        </header>
        <main class="main" id="main">\${renderer()}</main>
      </div>
      <div class="modal-mask" id="modal">
        <div class="modal">
          <h3 id="modal-title">确认危险操作</h3>
          <p id="modal-impact"></p>
          <p id="modal-recover"></p>
          <label>操作原因（必填，写入操作记录）</label>
          <textarea id="modal-reason" placeholder="请填写真实原因，最长 500 字"></textarea>
          <div class="btn-row">
            <button class="btn btn-danger" id="modal-ok" type="button">确认执行</button>
            <button class="btn btn-ghost" id="modal-cancel" type="button">取消</button>
          </div>
        </div>
      </div>
      <div class="toast" id="toast"></div>\`;
  }

  function paint() {
    app.innerHTML = state.authed ? renderShell() : renderLogin();
    bind();
  }

  function openConfirm(payload) {
    state.confirm = payload;
    const m = document.getElementById("modal");
    document.getElementById("modal-title").textContent = payload.title;
    document.getElementById("modal-impact").textContent = "影响：" + payload.impact;
    document.getElementById("modal-recover").textContent = "恢复路径：" + payload.recover;
    document.getElementById("modal-reason").value = "";
    m.classList.add("open");
  }

  function bind() {
    const form = document.getElementById("login-form");
    if (form) {
      form.addEventListener("submit", (e) => {
        e.preventDefault();
        state.authed = true;
        state.page = "dashboard";
        paint();
      });
      return;
    }

    document.querySelectorAll("[data-toggle]").forEach((b) => {
      b.addEventListener("click", () => {
        const k = b.getAttribute("data-toggle");
        state.open[k] = !state.open[k];
        paint();
      });
    });
    document.querySelectorAll("[data-nav]").forEach((a) => {
      a.addEventListener("click", (e) => {
        e.preventDefault();
        state.page = a.getAttribute("data-nav");
        state.menu = false;
        paint();
      });
    });
    document.querySelectorAll("[data-go]").forEach((b) => {
      b.addEventListener("click", () => {
        state.page = b.getAttribute("data-go");
        paint();
      });
    });
    document.querySelectorAll("[data-confirm]").forEach((b) => {
      b.addEventListener("click", () => openConfirm(JSON.parse(b.getAttribute("data-confirm"))));
    });
    const adminBtn = document.getElementById("admin-btn");
    if (adminBtn) adminBtn.addEventListener("click", () => {
      state.menu = !state.menu;
      document.getElementById("admin-menu").classList.toggle("open", state.menu);
    });
    document.querySelectorAll("[data-admin]").forEach((b) => {
      b.addEventListener("click", () => {
        const act = b.getAttribute("data-admin");
        if (act === "password" || act === "mfa") {
          toast("该能力后端接口未就绪，仅保留入口。");
          return;
        }
        if (act === "logs") {
          state.page = "security";
          state.menu = false;
          paint();
          toast("已打开安全与风控 · 登录事件（可按当前管理员过滤）");
          return;
        }
        if (act === "logout-others") {
          openConfirm({
            title: "退出其他登录",
            impact: "其他管理员会话将立即失效，当前窗口保持登录。",
            recover: "其他终端需重新登录。"
          });
          return;
        }
        if (act === "logout") {
          state.authed = false;
          state.menu = false;
          paint();
        }
      });
    });
    const collapse = document.getElementById("collapse-nav");
    if (collapse) collapse.addEventListener("click", () => {
      document.documentElement.classList.toggle("collapsed-side");
    });
    const cancel = document.getElementById("modal-cancel");
    const ok = document.getElementById("modal-ok");
    if (cancel) cancel.addEventListener("click", () => document.getElementById("modal").classList.remove("open"));
    if (ok) ok.addEventListener("click", () => {
      const reason = document.getElementById("modal-reason").value.trim();
      if (!reason) {
        toast("请填写操作原因");
        return;
      }
      document.getElementById("modal").classList.remove("open");
      toast("已记录操作原因并写入操作记录（演示）");
    });

    document.querySelector(".search")?.addEventListener("keydown", (e) => {
      if (e.key === "Enter") toast("全局搜索暂无统一接口，演示不并发拼接五个列表。");
    });
  }

  paint();
})();
`;

const htmlOf = (theme) => `<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>${theme.title}</title>
  <style>${theme.css}</style>
</head>
<body>
  <div id="app"></div>
  <script>
${core}
${shellJs}
  </script>
</body>
</html>
`;

for (const key of Object.keys(themes)) {
  const theme = themes[key];
  const out = path.join(__dirname, "..", theme.file);
  fs.writeFileSync(out, htmlOf(theme), "utf8");
  const stat = fs.statSync(out);
  console.log(theme.file, stat.size);
}
