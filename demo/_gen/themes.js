module.exports = {
  dense: {
    file: "demo-1-dense.html",
    title: "dongclaw 管理后台 · 紧凑数据型",
    styleName: "紧凑数据型",
    css: `
:root{
  --bg:#f3f4f6; --surface:#fff; --surface-2:#eef1f4; --line:#d5dbe3;
  --text:#1a2332; --muted:#5b6776; --accent:#e23b24; --accent-2:#1f4fbf;
  --ok:#157a3a; --warn:#b86a00; --bad:#c01818; --info:#1f4fbf;
  --shadow:none; --radius:2px; --font:12px; --pad:10px; --gap:8px;
  --sidebar:228px; --top:40px; --navbg:#1b2430; --navfg:#d7dde6; --navhi:#e23b24;
}
*{box-sizing:border-box} html,body{margin:0;height:100%;background:var(--bg);color:var(--text);
  font:var(--font)/1.35 "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif; letter-spacing:0}
button,input,select{font:inherit;color:inherit}
#app{min-height:100%}
.login{min-height:100%;display:flex;align-items:stretch;background:#e8ebef}
.login-panel{width:380px;background:#fff;border-right:1px solid var(--line);padding:28px 28px;display:flex;flex-direction:column;justify-content:center}
.brand{display:flex;align-items:center;gap:8px;font-weight:700;font-size:16px;letter-spacing:-.02em}
.brand img{width:36px;height:36px;object-fit:contain}
.login h1{margin:18px 0 4px;font-size:18px}
.login p.lead{margin:0 0 16px;color:var(--muted)}
.login label{display:block;margin:8px 0 4px;color:var(--muted)}
.login input{width:100%;height:30px;border:1px solid var(--line);border-radius:2px;padding:0 8px;background:#fff}
.login .btn{margin-top:14px;width:100%}
.login-aside{flex:1;display:flex;align-items:center;justify-content:center;background:
  repeating-linear-gradient(0deg,#eef1f4 0 1px,transparent 1px 24px),
  repeating-linear-gradient(90deg,#eef1f4 0 1px,transparent 1px 24px)}
.login-aside img{width:220px;opacity:.95}
.shell{display:grid;grid-template-columns:var(--sidebar) 1fr;grid-template-rows:var(--top) 1fr;height:100vh}
.sidebar{grid-row:1/3;background:var(--navbg);color:var(--navfg);display:flex;flex-direction:column;border-right:1px solid #10151c}
.side-brand{height:var(--top);display:flex;align-items:center;gap:6px;padding:0 10px;border-bottom:1px solid #10151c;font-weight:700}
.side-brand img{width:22px;height:22px}
.nav{flex:1;overflow:auto;padding:4px 0}
.nav-g{margin:2px 0}
.nav-g > button{width:100%;text-align:left;background:transparent;border:0;color:#9aa6b5;padding:6px 10px;display:flex;justify-content:space-between;cursor:pointer;font-weight:700;font-size:11px;text-transform:none}
.nav-g ul{list-style:none;margin:0;padding:0 0 4px}
.nav-g.collapsed ul{display:none}
.nav-g a{display:block;padding:4px 10px 4px 16px;color:#d7dde6;text-decoration:none;border-left:2px solid transparent}
.nav-g a:hover{background:#242e3c}
.nav-g a.is-on{background:#141b24;border-left-color:var(--navhi);color:#fff;font-weight:700}
.side-foot{padding:6px 10px;border-top:1px solid #10151c;font-size:11px;color:#8b96a4}
.topbar{display:flex;align-items:center;gap:10px;padding:0 10px;background:#fff;border-bottom:1px solid var(--line)}
.crumb{font-weight:700}
.search{flex:1;max-width:360px;height:26px;border:1px solid var(--line);padding:0 8px;border-radius:2px;background:#f8fafc}
.top-meta{color:var(--muted);font-size:11px}
.icon-btn{height:26px;border:1px solid var(--line);background:#fff;padding:0 8px;cursor:pointer;border-radius:2px}
.admin-wrap{position:relative}
.admin-menu{position:absolute;right:0;top:30px;width:220px;background:#fff;border:1px solid var(--line);z-index:20;display:none}
.admin-menu.open{display:block}
.admin-menu button,.admin-menu .item{display:block;width:100%;text-align:left;border:0;background:#fff;padding:7px 10px;cursor:pointer;border-bottom:1px solid #f0f2f5}
.admin-menu .tag{font-size:10px;color:#b86a00;margin-left:6px}
.main{overflow:auto;padding:10px 12px 28px;background:var(--bg)}
.page-head{display:flex;justify-content:space-between;align-items:flex-start;margin-bottom:8px;gap:10px}
.page-head h1{margin:0;font-size:16px;font-weight:700}
.page-desc{margin:3px 0 0;color:var(--muted);max-width:820px}
.filters{display:flex;flex-wrap:wrap;gap:6px;align-items:flex-end;background:#fff;border:1px solid var(--line);padding:8px;margin-bottom:8px}
.field{display:flex;flex-direction:column;gap:2px;font-size:11px;color:var(--muted)}
.field input,.field select{height:26px;border:1px solid var(--line);padding:0 6px;min-width:140px;background:#fff;border-radius:2px}
.filter-actions{display:flex;gap:6px;align-items:center}
.btn{height:26px;padding:0 10px;border:1px solid var(--line);background:#fff;cursor:pointer;border-radius:2px}
.btn-primary{background:#1f4fbf;border-color:#1f4fbf;color:#fff;font-weight:700}
.btn-danger{background:#c01818;border-color:#c01818;color:#fff}
.btn-ghost{background:#fff}
.btn[disabled]{opacity:.45;cursor:not-allowed}
.table-wrap{background:#fff;border:1px solid var(--line);overflow:auto}
table{width:100%;border-collapse:collapse;font-size:12px}
th,td{padding:5px 7px;border-bottom:1px solid #e6eaef;text-align:left;white-space:nowrap;vertical-align:middle}
th{background:#eef1f4;font-weight:700;position:sticky;top:0}
tr:nth-child(even) td{background:#fafbfc}
.pager{display:flex;justify-content:space-between;align-items:center;margin:6px 0 12px}
.pager-btns{display:flex;gap:4px}
.btn.is-active{background:#1b2430;color:#fff;border-color:#1b2430}
.metric-grid{display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:6px;margin-bottom:8px}
.metric{background:#fff;border:1px solid var(--line);padding:8px}
.metric h3{margin:0;font-size:11px;color:var(--muted);font-weight:600}
.metric strong{display:block;font-size:18px;margin:4px 0 2px}
.metric em{font-style:normal;color:var(--muted);font-size:11px}
.metric.warn{border-left:3px solid var(--warn)}
.split{display:grid;grid-template-columns:1fr 1fr;gap:8px;margin:8px 0}
.panel{background:#fff;border:1px solid var(--line);padding:8px;margin:8px 0}
.panel header{display:flex;justify-content:space-between;align-items:center;margin-bottom:6px}
.panel h2{margin:0;font-size:13px}
.sub{margin:10px 0 6px;font-size:12px}
.legend,.stat-row,.mini-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:6px;margin:6px 0}
.stat-row label,.mini-grid label{display:block;color:var(--muted);font-size:11px}
.hint{color:var(--muted);font-size:11px;margin:6px 0}
.badge{display:inline-block;padding:0 5px;border:1px solid var(--line);font-size:11px;line-height:16px;margin-right:3px}
.badge-ok{background:#e8f6ec;border-color:#b7e0c2}
.badge-warn{background:#fff4d6;border-color:#f0d48a}
.badge-bad{background:#fde8e8;border-color:#f0b4b4}
.badge-info{background:#e7eefc;border-color:#b9c9f3}
.badge-neutral{background:#f1f3f5}
.tabs,.seg{display:flex;gap:0;margin:0 0 8px;flex-wrap:wrap;border-bottom:1px solid var(--line)}
.tab,.seg-btn{border:0;background:transparent;padding:6px 10px;cursor:pointer;border-bottom:2px solid transparent}
.tab.is-on,.seg-btn.is-on{border-bottom-color:var(--accent);font-weight:700}
.kv{display:grid;grid-template-columns:1fr 1fr;gap:4px 12px;margin:0}
.kv div{display:grid;grid-template-columns:42% 58%;gap:6px;border-bottom:1px dotted #e5e8ec;padding:3px 0}
dt{color:var(--muted)} dd{margin:0;font-weight:600}
.flow{display:flex;flex-wrap:wrap;gap:4px;padding:0;margin:8px 0;list-style:none}
.flow li{border:1px solid var(--line);padding:3px 6px;background:#f8fafc}
.flow li.done{background:#e8f6ec}
.flow li.now{background:#fff4d6;font-weight:700}
.bars{display:flex;align-items:flex-end;gap:2px;height:36px}
.bars i{flex:1;background:#1f4fbf;display:block}
.spark{display:block;color:var(--accent)}
.list{margin:0;padding-left:16px}
.btn-row{display:flex;gap:6px;flex-wrap:wrap;margin:8px 0}
.link{border:0;background:none;color:#1f4fbf;cursor:pointer;padding:0;text-decoration:underline}
.chip-row{display:flex;gap:8px;align-items:center;margin:0 0 8px}
.mono{font-family:ui-monospace,Consolas,monospace;font-size:11px}
.card-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:8px}
.card{border:1px solid var(--line);background:#fff;padding:8px}
.avatar-ph{height:72px;background:#f0d2c8;display:flex;align-items:center;justify-content:center;font-weight:700}
.alert-panel{border-left:3px solid var(--warn)}
.modal-mask{position:fixed;inset:0;background:rgba(20,24,30,.45);display:none;align-items:center;justify-content:center;z-index:40}
.modal-mask.open{display:flex}
.modal{width:460px;background:#fff;border:1px solid var(--line);padding:12px}
.modal h3{margin:0 0 8px}
.modal textarea{width:100%;min-height:72px;border:1px solid var(--line)}
.toast{position:fixed;right:12px;bottom:12px;background:#1b2430;color:#fff;padding:8px 10px;display:none;z-index:50}
.collapsed-side .shell{grid-template-columns:46px 1fr}
.collapsed-side .nav-g a,.collapsed-side .side-foot span,.collapsed-side .brand-name{display:none}
@media(max-width:1200px){.metric-grid{grid-template-columns:repeat(3,1fr)}.split,.legend,.stat-row,.mini-grid{grid-template-columns:1fr 1fr}}
`
  },
  airy: {
    file: "demo-2-airy.html",
    title: "dongclaw 管理后台 · 留白现代型",
    styleName: "留白现代型",
    css: `
:root{
  --bg:#f6f1ea; --surface:#fffdf9; --line:#eadfd3; --text:#2a211c;
  --muted:#7a6b60; --accent:#e23b24; --accent-2:#2f6feb; --ok:#2f8f5b;
  --warn:#c47b12; --bad:#d13b2e; --info:#2f6feb;
  --shadow:0 18px 40px rgba(80,50,30,.06); --radius:18px; --font:15px;
  --sidebar:272px; --top:64px; --navbg:#fffdf9; --navfg:#2a211c;
}
*{box-sizing:border-box} html,body{margin:0;height:100%;background:var(--bg);color:var(--text);
  font:var(--font)/1.55 "Avenir Next", "PingFang SC", "Microsoft YaHei", sans-serif}
button,input,select{font:inherit}
.login{min-height:100%;display:flex;align-items:center;justify-content:center;gap:48px;padding:48px 16px;
  background:radial-gradient(900px 400px at 20% 0%,#ffe3d4,transparent),var(--bg)}
.login-aside{display:flex;align-items:center;justify-content:center}
.login-aside img{width:240px}
.login-panel{width:440px;background:#fffdf9;border-radius:28px;box-shadow:var(--shadow);padding:40px 36px}
.brand{display:flex;align-items:center;gap:12px;font-weight:600;font-size:22px}
.brand img{width:52px;height:52px}
.login h1{font-weight:560;font-size:28px;margin:28px 0 8px;letter-spacing:-.03em}
.login p.lead{color:var(--muted);margin:0 0 24px}
.login label{display:block;margin:14px 0 6px;color:var(--muted);font-size:13px}
.login input{width:100%;height:44px;border:1px solid var(--line);border-radius:14px;padding:0 14px;background:#fff}
.login .btn{margin-top:22px;width:100%;height:44px;border-radius:14px}
.shell{display:grid;grid-template-columns:var(--sidebar) 1fr;grid-template-rows:var(--top) 1fr;height:100vh}
.sidebar{grid-row:1/3;background:var(--navbg);padding:18px 14px;border-right:1px solid transparent}
.side-brand{display:flex;align-items:center;gap:10px;padding:8px 10px 22px;font-weight:650;font-size:20px}
.side-brand img{width:34px;height:34px}
.nav-g{margin-bottom:10px}
.nav-g > button{width:100%;border:0;background:transparent;text-align:left;padding:8px 12px;color:#9a8778;font-size:12px;letter-spacing:.08em;text-transform:uppercase;cursor:pointer}
.nav-g ul{list-style:none;margin:0;padding:0}
.nav-g.collapsed ul{display:none}
.nav-g a{display:block;padding:9px 14px;margin:2px 0;border-radius:12px;color:var(--text);text-decoration:none}
.nav-g a:hover{background:#f3e8dc}
.nav-g a.is-on{background:#2a211c;color:#fff}
.side-foot{margin-top:auto;padding:16px 12px;color:var(--muted);font-size:12px}
.sidebar{display:flex;flex-direction:column}
.topbar{display:flex;align-items:center;gap:16px;padding:0 28px}
.crumb{font-size:14px;color:var(--muted)}
.search{flex:1;max-width:420px;height:40px;border:0;border-radius:999px;padding:0 16px;background:#fff;box-shadow:var(--shadow)}
.top-meta{color:var(--muted);font-size:13px}
.icon-btn{height:40px;border:0;background:#fff;border-radius:999px;padding:0 14px;box-shadow:var(--shadow);cursor:pointer}
.admin-wrap{position:relative}
.admin-menu{position:absolute;right:0;top:48px;width:260px;background:#fff;border-radius:16px;box-shadow:var(--shadow);display:none;overflow:hidden;z-index:20}
.admin-menu.open{display:block}
.admin-menu button,.admin-menu .item{display:block;width:100%;text-align:left;border:0;background:#fff;padding:12px 16px;cursor:pointer}
.admin-menu .tag{font-size:11px;color:var(--warn);margin-left:6px}
.main{overflow:auto;padding:8px 32px 48px}
.page-head{display:flex;justify-content:space-between;align-items:flex-end;margin:8px 0 20px}
.page-head h1{margin:0;font-size:32px;font-weight:560;letter-spacing:-.03em}
.page-desc{margin:8px 0 0;color:var(--muted);max-width:640px}
.filters{display:flex;flex-wrap:wrap;gap:12px;align-items:flex-end;margin-bottom:18px}
.field{display:flex;flex-direction:column;gap:6px;font-size:12px;color:var(--muted)}
.field input,.field select{height:40px;border:0;border-radius:12px;padding:0 12px;min-width:160px;background:#fff;box-shadow:var(--shadow)}
.filter-actions{display:flex;gap:8px}
.btn{height:40px;padding:0 16px;border:0;background:#fff;border-radius:12px;box-shadow:var(--shadow);cursor:pointer}
.btn-primary{background:var(--accent);color:#fff}
.btn-danger{background:#2a211c;color:#fff}
.btn[disabled]{opacity:.4;cursor:not-allowed}
.table-wrap{background:#fff;border-radius:20px;box-shadow:var(--shadow);overflow:auto}
table{width:100%;border-collapse:collapse}
th,td{padding:14px 16px;text-align:left;border-bottom:1px solid #f0e7dc;white-space:nowrap}
th{color:var(--muted);font-weight:560;font-size:12px}
.pager{display:flex;justify-content:space-between;margin:16px 0 24px;color:var(--muted)}
.pager-btns{display:flex;gap:8px}
.metric-grid{display:grid;grid-template-columns:repeat(3,1fr);gap:16px;margin-bottom:20px}
.metric{background:#fff;border-radius:22px;padding:20px 22px;box-shadow:var(--shadow)}
.metric h3{margin:0;color:var(--muted);font-size:13px;font-weight:500}
.metric strong{display:block;font-size:28px;margin:10px 0 6px;letter-spacing:-.03em}
.metric em{font-style:normal;color:var(--muted);font-size:13px}
.metric.warn{background:linear-gradient(180deg,#fff,#fff1e8)}
.split{display:grid;grid-template-columns:1.2fr .8fr;gap:16px}
.panel{background:#fff;border-radius:22px;padding:20px;box-shadow:var(--shadow);margin:16px 0}
.panel header{display:flex;justify-content:space-between;align-items:center;margin-bottom:12px}
.panel h2{margin:0;font-size:18px;font-weight:560}
.legend,.stat-row,.mini-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:12px}
.hint{color:var(--muted);font-size:13px}
.badge{display:inline-flex;padding:2px 8px;border-radius:999px;font-size:12px;background:#f3e8dc}
.badge-ok{background:#e5f6ec}
.badge-warn{background:#fff0d6}
.badge-bad{background:#fde8e4}
.badge-info{background:#e7eefc}
.tabs,.seg{display:flex;gap:8px;margin-bottom:16px;flex-wrap:wrap}
.tab,.seg-btn{border:0;background:#fff;border-radius:999px;padding:8px 14px;box-shadow:var(--shadow);cursor:pointer}
.tab.is-on,.seg-btn.is-on{background:#2a211c;color:#fff}
.kv{display:grid;gap:10px}
.kv div{display:flex;justify-content:space-between;gap:16px;padding:8px 0;border-bottom:1px solid #f3e8dc}
dt{color:var(--muted)} dd{margin:0}
.flow{display:flex;flex-wrap:wrap;gap:8px;list-style:none;padding:0}
.flow li{padding:6px 10px;border-radius:999px;background:#f6f1ea}
.flow li.done{background:#e5f6ec}
.flow li.now{background:#ffe3d4}
.bars{display:flex;align-items:flex-end;gap:6px;height:48px}
.bars i{flex:1;background:#e23b24;border-radius:6px 6px 0 0;opacity:.8}
.spark{color:#e23b24}
.btn-row{display:flex;gap:10px;flex-wrap:wrap;margin:12px 0}
.link{border:0;background:none;color:var(--accent);cursor:pointer}
.chip-row{display:flex;gap:10px;align-items:center;margin-bottom:12px}
.mono{font-family:ui-monospace,Consolas,monospace;font-size:12px}
.card-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:16px}
.card{background:#fff;border-radius:20px;padding:12px;box-shadow:var(--shadow)}
.avatar-ph{height:96px;border-radius:16px;background:#ffd3c4;display:grid;place-items:center}
.alert-panel{background:#fff8ef}
.modal-mask{position:fixed;inset:0;background:rgba(42,33,28,.28);display:none;align-items:center;justify-content:center;z-index:40}
.modal-mask.open{display:flex}
.modal{width:480px;background:#fff;border-radius:20px;padding:24px;box-shadow:var(--shadow)}
.modal textarea{width:100%;min-height:80px;border:1px solid var(--line);border-radius:12px}
.toast{position:fixed;left:50%;bottom:24px;transform:translateX(-50%);background:#2a211c;color:#fff;padding:12px 16px;border-radius:999px;display:none;z-index:50}
.collapsed-side .shell{grid-template-columns:88px 1fr}
@media(max-width:1200px){.metric-grid,.card-grid,.split{grid-template-columns:1fr}}
`
  },
  dark: {
    file: "demo-3-console.html",
    title: "dongclaw 管理后台 · 深色控制台",
    styleName: "深色控制台型",
    css: `
:root{
  --bg:#0b0e14; --surface:#121722; --line:#243044; --text:#d7e0ea;
  --muted:#8b9bb0; --accent:#ff5a3c; --accent-2:#3dd6ff; --ok:#3ecf8e;
  --warn:#f5c14a; --bad:#ff5d73; --info:#3dd6ff;
  --shadow:0 0 0 1px #1b2433; --radius:4px; --font:13px;
  --sidebar:240px; --top:48px; --navbg:#080b10; --navfg:#c5d0dc;
}
*{box-sizing:border-box} html,body{margin:0;height:100%;background:var(--bg);color:var(--text);
  font:var(--font)/1.45 "IBM Plex Sans", "Segoe UI", "Microsoft YaHei", sans-serif}
button,input,select{font:inherit;color:inherit;background:var(--surface)}
.login{min-height:100%;display:grid;grid-template-columns:1fr 420px}
.login-aside{display:flex;align-items:center;justify-content:center;background:
  linear-gradient(160deg,#101826,#0b0e14 55%,#1a0f0c)}
.login-aside img{width:280px;filter:drop-shadow(0 0 24px rgba(255,90,60,.25))}
.login-panel{padding:48px 40px;border-left:1px solid var(--line);display:flex;flex-direction:column;justify-content:center;background:#0e121a}
.brand{display:flex;align-items:center;gap:10px;font-family:"IBM Plex Mono",Consolas,monospace;letter-spacing:.12em;text-transform:uppercase}
.brand img{width:40px;height:40px}
.login h1{font-size:22px;margin:28px 0 8px}
.login p.lead{color:var(--muted)}
.login label{display:block;margin:12px 0 6px;color:var(--accent-2);font-size:11px;letter-spacing:.08em;text-transform:uppercase}
.login input{width:100%;height:36px;border:1px solid var(--line);border-radius:4px;padding:0 10px}
.login .btn{margin-top:18px;width:100%}
.shell{display:grid;grid-template-columns:var(--sidebar) 1fr;grid-template-rows:var(--top) 1fr;height:100vh}
.sidebar{grid-row:1/3;background:var(--navbg);border-right:1px solid var(--line);display:flex;flex-direction:column}
.side-brand{height:var(--top);display:flex;align-items:center;gap:8px;padding:0 12px;border-bottom:1px solid var(--line);font-family:Consolas,monospace}
.side-brand img{width:24px}
.nav{flex:1;overflow:auto}
.nav-g > button{width:100%;text-align:left;background:transparent;border:0;color:#6f8096;padding:10px 12px 4px;font-size:10px;letter-spacing:.14em;text-transform:uppercase;cursor:pointer}
.nav-g ul{list-style:none;margin:0;padding:0}
.nav-g.collapsed ul{display:none}
.nav-g a{display:block;padding:6px 12px;color:var(--navfg);text-decoration:none;border-left:2px solid transparent}
.nav-g a.is-on{color:#fff;border-left-color:var(--accent);background:#121826;text-shadow:0 0 8px rgba(255,90,60,.35)}
.side-foot{padding:10px 12px;border-top:1px solid var(--line);color:#6f8096;font-family:Consolas,monospace;font-size:11px}
.topbar{display:flex;align-items:center;gap:12px;padding:0 14px;border-bottom:1px solid var(--line);background:#0e121a}
.crumb{font-family:Consolas,monospace;color:var(--accent-2)}
.search{flex:1;max-width:380px;height:30px;border:1px solid var(--line);padding:0 8px;border-radius:4px}
.top-meta{color:var(--muted)}
.icon-btn{height:30px;border:1px solid var(--line);padding:0 8px;cursor:pointer}
.admin-wrap{position:relative}
.admin-menu{position:absolute;right:0;top:36px;width:240px;background:#121722;border:1px solid var(--line);display:none;z-index:20}
.admin-menu.open{display:block}
.admin-menu button,.admin-menu .item{display:block;width:100%;text-align:left;border:0;border-bottom:1px solid var(--line);padding:8px 10px;cursor:pointer}
.admin-menu .tag{color:var(--warn);margin-left:6px;font-size:10px}
.main{overflow:auto;padding:14px 16px 32px}
.page-head{display:flex;justify-content:space-between;margin-bottom:12px}
.page-head h1{margin:0;font-size:18px}
.page-desc{color:var(--muted);margin:6px 0 0;max-width:760px}
.filters{display:flex;flex-wrap:wrap;gap:8px;align-items:flex-end;padding:10px;border:1px solid var(--line);background:#10151e;margin-bottom:10px}
.field{display:flex;flex-direction:column;gap:4px;color:var(--muted);font-size:11px}
.field input,.field select{height:30px;border:1px solid var(--line);padding:0 8px;min-width:140px}
.filter-actions{display:flex;gap:6px}
.btn{height:30px;padding:0 10px;border:1px solid var(--line);cursor:pointer}
.btn-primary{background:#ff5a3c;border-color:#ff5a3c;color:#140806;font-weight:700}
.btn-danger{background:#2a1218;border-color:#ff5d73;color:#ff5d73}
.btn[disabled]{opacity:.4;cursor:not-allowed}
.table-wrap{border:1px solid var(--line);overflow:auto;background:#10151e}
table{width:100%;border-collapse:collapse}
th,td{padding:7px 8px;border-bottom:1px solid #1c2636;text-align:left;white-space:nowrap}
th{color:#8b9bb0;font-weight:600;font-size:11px}
.pager{display:flex;justify-content:space-between;margin:8px 0 14px;color:var(--muted)}
.metric-grid{display:grid;grid-template-columns:repeat(6,1fr);gap:8px}
.metric{border:1px solid var(--line);padding:10px;background:#10151e}
.metric h3{margin:0;color:var(--muted);font-size:11px;font-weight:500}
.metric strong{display:block;font-size:20px;margin:6px 0;font-family:Consolas,monospace}
.metric em{font-style:normal;color:var(--muted)}
.metric.warn{box-shadow:inset 3px 0 0 var(--warn)}
.split{display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:10px}
.panel{border:1px solid var(--line);padding:10px;margin:10px 0;background:#10151e}
.panel header{display:flex;justify-content:space-between;margin-bottom:8px}
.panel h2{margin:0;font-size:14px}
.legend,.stat-row,.mini-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:8px}
.hint{color:var(--muted)}
.badge{display:inline-block;padding:0 6px;border:1px solid var(--line);font-family:Consolas,monospace;font-size:11px}
.badge-ok{color:var(--ok);border-color:#215c43}
.badge-warn{color:var(--warn);border-color:#6b5420}
.badge-bad{color:var(--bad);border-color:#6b2430}
.badge-info{color:var(--info);border-color:#245868}
.tabs,.seg{display:flex;gap:0;border-bottom:1px solid var(--line);margin-bottom:10px;flex-wrap:wrap}
.tab,.seg-btn{border:0;background:transparent;color:var(--muted);padding:8px 10px;cursor:pointer}
.tab.is-on,.seg-btn.is-on{color:var(--accent-2);box-shadow:inset 0 -2px 0 var(--accent-2)}
.kv{display:grid;grid-template-columns:1fr 1fr;gap:6px}
.kv div{display:grid;grid-template-columns:46% 54%;gap:8px}
dt{color:var(--muted)} dd{margin:0;font-family:Consolas,monospace}
.flow{display:flex;flex-wrap:wrap;gap:6px;list-style:none;padding:0}
.flow li{border:1px dashed var(--line);padding:4px 6px}
.flow li.done{border-style:solid;color:var(--ok)}
.flow li.now{border-color:var(--accent);color:var(--accent)}
.bars{display:flex;align-items:flex-end;gap:3px;height:40px}
.bars i{flex:1;background:var(--accent-2)}
.spark{color:var(--accent)}
.btn-row{display:flex;gap:8px;flex-wrap:wrap;margin:8px 0}
.link{border:0;background:none;color:var(--accent-2);cursor:pointer}
.chip-row{display:flex;gap:8px;margin-bottom:8px}
.mono{font-family:Consolas,monospace}
.card-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:8px}
.card{border:1px solid var(--line);padding:8px}
.avatar-ph{height:70px;background:#2a1612;display:grid;place-items:center;color:var(--accent)}
.alert-panel{border-color:var(--warn)}
.modal-mask{position:fixed;inset:0;background:rgba(0,0,0,.55);display:none;align-items:center;justify-content:center;z-index:40}
.modal-mask.open{display:flex}
.modal{width:460px;background:#121722;border:1px solid var(--line);padding:16px}
.modal textarea{width:100%;min-height:72px;border:1px solid var(--line);padding:8px}
.toast{position:fixed;right:12px;bottom:12px;background:#3dd6ff;color:#041016;padding:8px 10px;display:none;z-index:50}
.collapsed-side .shell{grid-template-columns:52px 1fr}
@media(max-width:1200px){.metric-grid{grid-template-columns:repeat(2,1fr)}.split{grid-template-columns:1fr}}
`
  },
  cards: {
    file: "demo-4-cards.html",
    title: "dongclaw 管理后台 · 卡片亲和型",
    styleName: "卡片亲和型",
    css: `
:root{
  --bg:#fff5ef; --surface:#fff; --line:#ffd4c4; --text:#3b241c;
  --muted:#8a6256; --accent:#e23b24; --accent-2:#2f7de1; --ok:#1f9d62;
  --warn:#e3941a; --bad:#e23b24; --info:#2f7de1;
  --shadow:0 8px 0 #ffd4c4; --radius:24px; --font:14px;
  --sidebar:260px; --top:72px; --navbg:#fff; --navfg:#3b241c;
}
*{box-sizing:border-box} html,body{margin:0;height:100%;background:var(--bg);color:var(--text);
  font:var(--font)/1.5 "Trebuchet MS", "PingFang SC", "Microsoft YaHei", sans-serif}
button,input,select{font:inherit}
.login{min-height:100%;display:flex;align-items:center;justify-content:center;gap:48px;padding:32px;
  background:linear-gradient(180deg,#ffe8dc,#fff5ef 40%,#fff)}
.login-aside img{width:260px}
.login-panel{width:420px;background:#fff;border:3px solid #1f2a44;border-radius:28px;box-shadow:8px 8px 0 #1f2a44;padding:28px}
.brand{display:flex;align-items:center;gap:10px;font-weight:800;font-size:22px}
.brand img{width:48px;height:48px}
.login h1{margin:18px 0 6px;font-size:26px}
.login p.lead{color:var(--muted);margin:0 0 16px}
.login label{display:block;margin:10px 0 4px;font-weight:700}
.login input{width:100%;height:42px;border:2px solid #1f2a44;border-radius:14px;padding:0 12px}
.login .btn{margin-top:16px;width:100%;height:44px;border-radius:14px}
.shell{display:grid;grid-template-columns:var(--sidebar) 1fr;grid-template-rows:var(--top) 1fr;height:100vh;background:
  radial-gradient(circle at 10% 20%,#ffe0d2 0 18%,transparent 19%),var(--bg)}
.sidebar{grid-row:1/3;margin:16px;background:#fff;border:3px solid #1f2a44;border-radius:28px;box-shadow:6px 6px 0 #1f2a44;display:flex;flex-direction:column;overflow:hidden}
.side-brand{display:flex;align-items:center;gap:8px;padding:16px;font-weight:800}
.side-brand img{width:36px}
.nav{flex:1;overflow:auto;padding:0 10px 10px}
.nav-g > button{width:100%;border:0;background:transparent;text-align:left;padding:10px 8px 4px;font-weight:800;cursor:pointer}
.nav-g ul{list-style:none;margin:0;padding:0}
.nav-g.collapsed ul{display:none}
.nav-g a{display:block;padding:8px 10px;margin:4px 0;border-radius:12px;text-decoration:none;color:var(--text)}
.nav-g a.is-on{background:#ffe0d2;border:2px solid #1f2a44;font-weight:800}
.side-foot{padding:12px 16px;color:var(--muted)}
.topbar{display:flex;align-items:center;gap:12px;margin:16px 16px 0 0}
.crumb{font-weight:800}
.search{flex:1;height:44px;border:3px solid #1f2a44;border-radius:16px;padding:0 14px;background:#fff}
.icon-btn{height:44px;border:3px solid #1f2a44;background:#fff;border-radius:16px;padding:0 12px;cursor:pointer;box-shadow:3px 3px 0 #1f2a44}
.admin-wrap{position:relative}
.admin-menu{position:absolute;right:0;top:52px;width:250px;background:#fff;border:3px solid #1f2a44;border-radius:16px;display:none;z-index:20;overflow:hidden}
.admin-menu.open{display:block}
.admin-menu button,.admin-menu .item{display:block;width:100%;text-align:left;border:0;background:#fff;padding:10px 12px;cursor:pointer}
.admin-menu .tag{color:var(--warn);font-size:12px;margin-left:6px}
.main{overflow:auto;padding:8px 20px 40px 8px}
.page-head{display:flex;justify-content:space-between;align-items:flex-start;margin:8px 0 14px}
.page-head h1{margin:0;font-size:28px}
.page-desc{color:var(--muted);max-width:680px}
.filters{display:flex;flex-wrap:wrap;gap:10px;align-items:flex-end;background:#fff;border:3px solid #1f2a44;border-radius:20px;padding:12px;margin-bottom:14px;box-shadow:4px 4px 0 #1f2a44}
.field{display:flex;flex-direction:column;gap:4px;font-size:12px;font-weight:700}
.field input,.field select{height:38px;border:2px solid #1f2a44;border-radius:12px;padding:0 8px;min-width:140px}
.filter-actions{display:flex;gap:8px}
.btn{height:38px;padding:0 12px;border:2px solid #1f2a44;background:#fff;border-radius:12px;cursor:pointer;font-weight:800}
.btn-primary{background:#e23b24;color:#fff}
.btn-danger{background:#1f2a44;color:#fff}
.btn[disabled]{opacity:.4;cursor:not-allowed}
.table-wrap{background:#fff;border:3px solid #1f2a44;border-radius:20px;overflow:auto;box-shadow:4px 4px 0 #1f2a44}
table{width:100%;border-collapse:collapse}
th,td{padding:10px 12px;text-align:left;border-bottom:1px solid #ffe0d2;white-space:nowrap}
th{background:#fff3ec}
.pager{display:flex;justify-content:space-between;margin:12px 0}
.metric-grid{display:grid;grid-template-columns:repeat(3,1fr);gap:12px}
.metric{background:#fff;border:3px solid #1f2a44;border-radius:20px;padding:14px;box-shadow:4px 4px 0 #ffb199}
.metric h3{margin:0;font-size:13px}
.metric strong{display:block;font-size:26px;margin:6px 0}
.metric em{font-style:normal;color:var(--muted)}
.split{display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-top:12px}
.panel{background:#fff;border:3px solid #1f2a44;border-radius:20px;padding:14px;margin:12px 0;box-shadow:4px 4px 0 #1f2a44}
.panel header{display:flex;justify-content:space-between;margin-bottom:8px}
.panel h2{margin:0}
.legend,.stat-row,.mini-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:8px}
.hint{color:var(--muted)}
.badge{display:inline-block;padding:2px 8px;border:2px solid #1f2a44;border-radius:999px;font-size:12px;background:#fff}
.badge-ok{background:#d9f5e6}
.badge-warn{background:#ffe7b3}
.badge-bad{background:#ffd0c8}
.badge-info{background:#dce9ff}
.tabs,.seg{display:flex;gap:8px;flex-wrap:wrap;margin-bottom:12px}
.tab,.seg-btn{border:2px solid #1f2a44;background:#fff;border-radius:999px;padding:6px 12px;cursor:pointer;font-weight:700}
.tab.is-on,.seg-btn.is-on{background:#ffe0d2}
.kv{display:grid;gap:6px}
.kv div{display:flex;justify-content:space-between;gap:10px;background:#fff8f4;border-radius:12px;padding:8px 10px}
dt{color:var(--muted)} dd{margin:0;font-weight:800}
.flow{display:flex;flex-wrap:wrap;gap:8px;list-style:none;padding:0}
.flow li{border:2px solid #1f2a44;border-radius:999px;padding:4px 8px;background:#fff}
.flow li.done{background:#d9f5e6}
.flow li.now{background:#ffe0d2}
.bars{display:flex;align-items:flex-end;gap:5px;height:46px}
.bars i{flex:1;background:#e23b24;border-radius:8px 8px 0 0}
.btn-row{display:flex;gap:8px;flex-wrap:wrap;margin:8px 0}
.link{border:0;background:none;color:#e23b24;font-weight:800;cursor:pointer}
.chip-row{display:flex;gap:8px;margin-bottom:8px}
.mono{font-family:Consolas,monospace}
.card-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:12px}
.card{background:#fff;border:3px solid #1f2a44;border-radius:18px;padding:10px;box-shadow:4px 4px 0 #ffb199}
.avatar-ph{height:84px;border-radius:14px;background:#ffd4c4;display:grid;place-items:center;font-weight:800}
.alert-panel{background:#fff4d6}
.modal-mask{position:fixed;inset:0;background:rgba(31,42,68,.35);display:none;align-items:center;justify-content:center;z-index:40}
.modal-mask.open{display:flex}
.modal{width:460px;background:#fff;border:3px solid #1f2a44;border-radius:20px;padding:18px;box-shadow:8px 8px 0 #1f2a44}
.modal textarea{width:100%;min-height:72px;border:2px solid #1f2a44;border-radius:12px}
.toast{position:fixed;left:50%;bottom:20px;transform:translateX(-50%);background:#1f2a44;color:#fff;padding:10px 14px;border-radius:999px;display:none;z-index:50}
.collapsed-side .shell{grid-template-columns:96px 1fr}
@media(max-width:1200px){.metric-grid,.split,.card-grid{grid-template-columns:1fr}}
`
  }
};
