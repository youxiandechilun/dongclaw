const http = require("http");
const fs = require("fs");
const path = require("path");

const root = path.resolve("E:/dongclaw");
const mime = {
  ".html": "text/html; charset=utf-8",
  ".png": "image/png",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8"
};

const server = http
  .createServer((req, res) => {
    let urlPath = decodeURIComponent((req.url || "/").split("?")[0]);
    if (urlPath === "/") urlPath = "/demo/";
    const fp = path.normalize(path.join(root, urlPath));
    if (!fp.startsWith(root)) {
      res.writeHead(403);
      res.end("forbidden");
      return;
    }
    fs.stat(fp, (err, st) => {
      if (err) {
        res.writeHead(404);
        res.end("not found " + urlPath);
        return;
      }
      if (st.isDirectory()) {
        res.writeHead(200, { "content-type": "text/html; charset=utf-8" });
        res.end(fs.readdirSync(fp).join("<br>"));
        return;
      }
      res.writeHead(200, { "content-type": mime[path.extname(fp)] || "application/octet-stream" });
      fs.createReadStream(fp).pipe(res);
    });
  })
  .listen(0, "127.0.0.1", () => {
    const addr = server.address();
    console.log("listening " + addr.port);
  });
