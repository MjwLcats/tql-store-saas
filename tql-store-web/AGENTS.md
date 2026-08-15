# TQL Store Web 开发规则

## 适用范围

本文件适用于整个 `tql-store-web` 工作区。用户当前任务中的明确要求优先；未明确允许偏离时，下列规则为强制要求。

## UI/UX 任务

创建或修改页面、组件、布局、样式、颜色、图标、表格、表单、弹窗、抽屉、导航、交互、响应式或可访问性时，必须遵循仓库设计体系 `docs/ui/`（唯一事实来源），先阅读 `docs/ui/00-使用说明.md` 和 `docs/ui/01-设计原则.md`。

开始编码前必须：

1. 阅读 `docs/ui/00-使用说明.md` 和 `docs/ui/01-设计原则.md`。
2. 将页面归类为 P01～P08，并读取 `docs/ui/02-页面模板/` 中对应模板。
3. 按需读取组件、交互和代码规范，不要无目的加载全部文档。
4. 检查至少一个同类型现有页面。
5. 按“业务组件 → 项目通用组件 → Arco Design Vue → 新建通用组件 → 页面局部实现”的顺序复用。

UI/UX Pro Max 只用于布局、层级、交互、响应式、可访问性和质量检查。项目规范是唯一事实来源，组件实现必须使用 `@tql-store/ui` 或 `@arco-design/web-vue`。

## 技术和依赖约束

- 使用 Vue 3、TypeScript、Composition API、`<script setup>`、Vite、Pinia、Vue Router、Arco Design Vue 和 pnpm workspace。
- 禁止引入 Element Plus、Ant Design Vue、shadcn/ui、Bootstrap、Tailwind UI 或其他完整 UI 组件库。
- 未经用户明确批准，不得新增生产依赖。
- 不得修改 `node_modules`、`dist`、`unpackage` 或其他生成产物。
- 不得破坏现有接口、路由、权限、数据范围、国际化或业务状态。
- API、表单和表格行必须有明确类型；避免 `any`。

## 视觉与交互约束

- 使用 `packages/config/src/theme.css` 中的 `--tql-*` Token；页面不得自行建立新的颜色、间距、圆角或阴影体系。
- 保持 Arco 企业后台、飞书式清爽层级和火山引擎式专业数据感。
- 禁止大面积渐变、玻璃拟态、重阴影、巨大圆角、无意义装饰色块和过度动画。
- 查询区统一复用 `tql-search-*` 样式；不得编写页面私有查询布局。
- 必须覆盖 Loading、空数据、查询无结果、失败重试、无权限和危险操作确认。
- 纯图标按钮必须有可访问名称或 Tooltip；不得移除可见焦点状态。

## 完成标准

完成前必须执行：

1. `pnpm ui:check`
2. `pnpm typecheck`
3. 与改动风险相匹配的测试
4. `pnpm build`（涉及构建、共享包或跨应用改动时）
5. 按 `docs/ui/08-页面审查规范.md` 自检

若某项无法执行，必须说明原因和未验证风险，不得声称已经完全验证。

交付时简要列出：页面模板、复用组件、使用的 Token、验证命令，以及任何经用户允许的规范偏离。

## 规则优先级

1. 用户当前任务中的明确要求
2. 本文件与更近目录中的 `AGENTS.md`
3. `docs/ui/` 设计体系
4. 当前同类标准页面
5. Arco Design 默认规范
6. 自行推断
