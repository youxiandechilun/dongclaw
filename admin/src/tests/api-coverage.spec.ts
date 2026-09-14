import { readdirSync, readFileSync } from "node:fs";
import { extname, join } from "node:path";
import { describe, expect, it } from "vitest";

const sourceRoot = join(process.cwd(), "src");
const ADMIN_UI_HIDDEN_OPERATIONS = new Set([
  "GET /api/admin/v1/custom-assistants/creation-settings",
  "PATCH /api/admin/v1/custom-assistants/creation-settings",
  "GET /api/admin/v1/custom-assistants/metrics",
]);

function sourceFiles(directory: string): string[] {
  const files: string[] = [];
  for (const entry of readdirSync(directory, { withFileTypes: true })) {
    const path = join(directory, entry.name);
    if (entry.isDirectory()) files.push(...sourceFiles(path));
    else if ([".ts", ".vue"].includes(extname(entry.name))) files.push(path);
  }
  return files;
}

function openApiOperations(schema: string): Set<string> {
  const begin = schema.indexOf("export interface paths {");
  const end = schema.indexOf("export type webhooks", begin);
  if (begin < 0 || end < 0) throw new Error("无法定位生成契约中的 paths 定义。");
  const operations = new Set<string>();
  let currentPath = "";
  for (const line of schema.slice(begin, end).split(/\r?\n/)) {
    const pathMatch = /^    "([^"]+)": \{$/.exec(line);
    if (pathMatch) currentPath = pathMatch[1] ?? "";
    const methodMatch = /^        (get|post|put|patch|delete): operations\[/.exec(line);
    if (currentPath && methodMatch) operations.add(`${methodMatch[1]?.toUpperCase()} ${currentPath}`);
  }
  return operations;
}

function sourceCalls(): Set<string> {
  const calls = new Set<string>();
  const callPattern = /api\.(GET|POST|PUT|PATCH|DELETE)\(\s*["']([^"']+)["']/g;
  for (const path of sourceFiles(sourceRoot)) {
    const normalized = path.replaceAll("\\", "/");
    if (normalized.includes("/api/generated/") || normalized.includes("/tests/")) continue;
    const content = readFileSync(path, "utf8");
    for (const match of content.matchAll(callPattern)) calls.add(`${match[1]} ${match[2]}`);
  }
  return calls;
}

describe("管理员 OpenAPI 调用覆盖", () => {
  it("生成契约中的管理员接口均有手写调用实现", () => {
    const schemaPath = join(sourceRoot, "api", "generated", "schema.d.ts");
    const operations = openApiOperations(readFileSync(schemaPath, "utf8"));
    const calls = sourceCalls();
    const missing = [...operations].filter((operation) =>
      !ADMIN_UI_HIDDEN_OPERATIONS.has(operation) && !calls.has(operation));
    expect(operations.size).toBeGreaterThan(0);
    expect(missing).toEqual([]);
  });
});
