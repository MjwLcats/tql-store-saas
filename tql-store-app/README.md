# tql-store-app

TQL Store 当前移动端工程，技术基线为 **uni-app x**。工程身份由 `manifest.json` 中的 `uni-app-x` 配置以及 `App.uvue`、`main.uts`、`.uvue` 页面确认，不由目录名称判断。

## 开发约束

- 页面和业务组件使用 `.uvue`。
- API、状态、类型和业务逻辑使用 `.uts`。
- 禁止普通 uni-app 的 `.vue`、`.js`、`.ts` 业务代码。
- 禁止编辑或提交 `unpackage/`。
- 开发规范见 [`docs/development/uni-app-x-development.md`](../docs/development/uni-app-x-development.md)。
- App 设计体系见 [`docs/ui/README.md`](docs/ui/README.md)。
- AI/工程强制规则见 [`AGENTS.md`](AGENTS.md)。

## 运行与验证

使用 HBuilderX 打开本目录并运行到本次支持的目标平台。提交前记录 HBuilderX 版本，并验证登录、导航、返回栈、安全区、弱网处理和本次修改的核心流程。
