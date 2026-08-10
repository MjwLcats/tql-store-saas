import { readFile, readdir, writeFile } from 'node:fs/promises';
import path from 'node:path';
import process from 'node:process';

const root = process.cwd();
const baselineFile = path.join(root, 'scripts', 'ui-check-baseline.json');
const writeBaseline = process.argv.includes('--write-baseline');
const sourceRoots = ['apps', 'packages'];
const sourceExtensions = new Set(['.vue', '.ts', '.tsx', '.js', '.jsx', '.css', '.scss', '.less']);
const ignoredDirectories = new Set(['node_modules', 'dist', 'coverage', 'unpackage', '.git']);

const blockingRules = [
  {
    id: 'restricted-ui-library',
    message: '禁止引入项目约定之外的完整 UI 组件库',
    pattern: /(?:from\s+|import\s*\()["'](?:element-plus|ant-design-vue|bootstrap|@headlessui\/vue|shadcn[^"']*)["']/g,
  },
  {
    id: 'generated-output-reference',
    message: '源码不得引用 dist、unpackage 或 node_modules 中的文件',
    pattern: /(?:from\s+|import\s*\()["'][^"']*(?:node_modules|\/dist\/|\/unpackage\/)[^"']*["']/g,
  },
];

const advisoryRules = [
  {
    id: 'raw-hex-color',
    message: '业务源码发现硬编码颜色；新增代码应改用 --tql-* Token',
    pattern: /#[0-9a-fA-F]{3,8}\b/g,
    exclude: (file) => file.endsWith(path.join('packages', 'config', 'src', 'theme.css')),
  },
  {
    id: 'important-style',
    message: '发现 !important；请确认无法通过组件 props、作用域或 Token 解决',
    pattern: /!important\b/g,
  },
  {
    id: 'inline-style',
    message: '发现模板行内 style；新增样式应使用 class 和 Token',
    pattern: /\bstyle\s*=\s*["']/g,
    include: (file) => file.endsWith('.vue'),
  },
];

async function walk(directory) {
  const entries = await readdir(directory, { withFileTypes: true });
  const files = [];
  for (const entry of entries) {
    if (entry.isDirectory() && ignoredDirectories.has(entry.name)) continue;
    const absolute = path.join(directory, entry.name);
    if (entry.isDirectory()) files.push(...await walk(absolute));
    else if (sourceExtensions.has(path.extname(entry.name))) files.push(absolute);
  }
  return files;
}

function lineNumber(content, index) {
  return content.slice(0, index).split('\n').length;
}

const files = [];
for (const sourceRoot of sourceRoots) {
  try {
    files.push(...await walk(path.join(root, sourceRoot)));
  } catch (error) {
    if (error?.code !== 'ENOENT') throw error;
  }
}

const blockers = [];
const advisories = [];
for (const file of files) {
  const relative = path.relative(root, file);
  const content = await readFile(file, 'utf8');
  for (const [severity, rules, output] of [
    ['ERROR', blockingRules, blockers],
    ['WARN', advisoryRules, advisories],
  ]) {
    for (const rule of rules) {
      if (rule.include && !rule.include(relative)) continue;
      if (rule.exclude && rule.exclude(relative)) continue;
      rule.pattern.lastIndex = 0;
      for (const match of content.matchAll(rule.pattern)) {
        output.push(`${severity} ${relative}:${lineNumber(content, match.index)} [${rule.id}] ${rule.message}`);
      }
    }
  }
}

const advisoryCounts = advisories.reduce((counts, item) => {
  const match = item.match(/^WARN (.+:\d+) \[([^\]]+)\]/);
  if (!match) return counts;
  const file = match[1].replace(/:\d+$/, '');
  const key = `${file}::${match[2]}`;
  counts[key] = (counts[key] ?? 0) + 1;
  return counts;
}, {});

if (writeBaseline) {
  await writeFile(baselineFile, `${JSON.stringify(advisoryCounts, null, 2)}\n`, 'utf8');
  console.log(`UI advisory baseline updated: ${path.relative(root, baselineFile)}`);
} else {
  let baseline = {};
  try {
    baseline = JSON.parse(await readFile(baselineFile, 'utf8'));
  } catch (error) {
    if (error?.code !== 'ENOENT') throw error;
    blockers.push('ERROR scripts/ui-check-baseline.json [missing-baseline] 缺少 UI 遗留基线，请运行 pnpm ui:baseline');
  }
  for (const [key, count] of Object.entries(advisoryCounts)) {
    const allowed = baseline[key] ?? 0;
    if (count > allowed) {
      blockers.push(`ERROR ${key.replace('::', ' [')}]: ${count} > baseline ${allowed} [ui-regression] 新增 UI 规范违规`);
    }
  }
}

console.log(`UI check scanned ${files.length} source files.`);
for (const item of blockers) console.error(item);
for (const item of advisories.slice(0, 50)) console.warn(item);
if (advisories.length > 50) console.warn(`WARN 另有 ${advisories.length - 50} 条建议未展开。`);
console.log(`UI check result: ${blockers.length} blocking, ${advisories.length} advisory.`);
if (!writeBaseline && blockers.length > 0) process.exitCode = 1;
