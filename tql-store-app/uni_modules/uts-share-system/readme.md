# uts-share-system 系统分享插件

跨平台调用系统分享面板，支持 **Android / iOS / HarmonyOS（鸿蒙）**，支持视频、图片、文件、链接、文本分享，并支持选择本地视频分享与远程文件下载后分享。

兼容 **uni-app（vue3）App 端** 与 **uni-app-x（uvue）App 端**（均支持 Android / iOS / Harmony）。
Web 端、微信小程序端暂不支持系统分享面板，调用会触发 `fail` 回调。

> 调用方式两种工程完全一致：`import * as share from '@/uni_modules/uts-share-system'`。

## 安装

将本插件放入项目 `uni_modules/uts-share-system/` 目录（HBuilderX 导入插件亦可）。

## 使用

```ts
import * as share from '@/uni_modules/uts-share-system'

// 1. 分享视频（本地路径或 /static 资源）
share.shareWithSystem({
  type: 'video',
  videoUrl: '/static/demo.mp4',
  title: '一个视频'
} as share.UxShareOptions)

// 2. 选择视频并分享（安卓 / iOS / 鸿蒙）
share.chooseAndShareVideo({
  title: '分享视频',
  success: (res) => console.log(res.errMsg),
  fail: (res) => console.log(res.errMsg)
})

// 3. 远程文件：先下载到本地再分享（video / image / file 通用）
share.shareWithSystem({
  type: 'video',
  remoteUrl: 'https://example.com/demo.mp4',
  title: '分享远程视频'
} as share.UxShareOptions)

// 4. 分享图片
share.shareWithSystem({
  type: 'image',
  imageUrl: '/static/logo.png'
} as share.UxShareOptions)

// 5. 分享普通文件
share.shareWithSystem({
  type: 'file',
  filePath: '/static/demo.zip'
} as share.UxShareOptions)

// 6. 分享文本 / 链接
share.shareWithSystem({
  type: 'text',
  summary: '这是一段要分享的文本'
} as share.UxShareOptions)

share.shareWithSystem({
  type: 'link',
  href: 'https://uniapp.dcloud.net.cn',
  summary: 'uni-app 官方文档'
} as share.UxShareOptions)
```

## API

| 方法 | 说明 |
| --- | --- |
| `shareWithSystem(options)` | 统一分享入口，按 `type` 调用系统分享 |
| `chooseAndShareVideo(options?)` | 调起相册/相机选择视频后系统分享 |

### UxShareOptions

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `type` | `'text' \| 'link' \| 'image' \| 'video' \| 'file'` | 必填，分享类型 |
| `title` | `string` | 标题 |
| `summary` | `string` | 描述 / 文本内容（text 类型使用） |
| `href` | `string` | 链接地址（link 类型使用） |
| `imageUrl` | `string` | 图片本地路径（image 类型） |
| `videoUrl` | `string` | 视频本地路径（video 类型） |
| `filePath` | `string` | 文件本地路径（file 类型） |
| `remoteUrl` | `string` | 远程文件地址，设置后先下载再分享 |

## 各平台实现要点

- **Android**：通过 `Intent.ACTION_SEND` + 自定义 `FileProvider`（`包名.utsShareSystem.fileprovider`）生成 `content://` uri，并授予接收方读取权限；视频 `video/*`、图片 `image/*`、文件按扩展名匹配 MIME。
- **iOS**：通过 `UIActivityViewController` 分享；视频/文件用 `URL(fileURLWithPath:)`，图片用 `UIImage(contentsOfFile:)`；iPad 已处理 `popoverPresentationController` 锚点避免崩溃。
- **HarmonyOS**：通过 `@kit.ShareKit`（`systemShare.SharedData` + `ShareController.show`）拉起系统分享面板；视频使用 `utd.UniformDataType.VIDEO`，文件按扩展名匹配 UTD。

## 注意事项

- 远程文件分享依赖 `uni.downloadFile`，小程序端需配置合法域名。
- 真机验证需使用自定义基座或云打包（UTS 原生插件无法在纯模拟器/标准基座直接运行）。
