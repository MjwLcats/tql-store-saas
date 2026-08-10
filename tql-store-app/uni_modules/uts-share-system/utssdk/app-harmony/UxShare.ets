import { UTSHarmony } from '@dcloudio/uni-app-runtime';
import { systemShare } from '@kit.ShareKit';
import { uniformTypeDescriptor as utd } from '@kit.ArkData';
import { common } from '@kit.AbilityKit';
import { fileUri } from '@kit.CoreFileKit';
import { BusinessError } from '@kit.BasicServicesKit';
import { Context } from '@kit.AbilityKit';
import { UIContext } from '@kit.ArkUI';

export function share(
  type: string,
  title: string,
  summary: string,
  href: string,
  imageUrl: string,
  videoUrl: string,
  filePath: string,
  success: () => void,
  fail: (err: string) => void
) {
  const uiContext: UIContext | undefined = UTSHarmony.getCurrentWindow()?.getUIContext();
  if (uiContext == undefined) {
    fail('无法获取 UIContext')
    return
  }

  let shareData: systemShare.SharedData | null = null

  if (type == 'image') {
    if (imageUrl == '') {
      fail('imageUrl 不能为空')
      return
    }
    let path: string = UTSHarmony.getResourcePath(imageUrl) ?? ''
    let ext: string = path.split('.').pop()?.toLowerCase() ?? ''
    let utdTypeId = utd.getUniformDataTypeByFilenameExtension('.' + ext, utd.UniformDataType.IMAGE)
    shareData = new systemShare.SharedData({
      utd: utdTypeId,
      uri: fileUri.getUriFromPath(path),
      title: title,
      description: summary,
    })
  } else if (type == 'video') {
    if (videoUrl == '') {
      fail('videoUrl 不能为空')
      return
    }
    let path: string = UTSHarmony.getResourcePath(videoUrl) ?? ''
    let ext: string = path.split('.').pop()?.toLowerCase() ?? ''
    let utdTypeId = ext != '' ? utd.getUniformDataTypeByFilenameExtension('.' + ext, utd.UniformDataType.VIDEO) : utd.UniformDataType.VIDEO
    shareData = new systemShare.SharedData({
      utd: utdTypeId,
      uri: fileUri.getUriFromPath(path),
      title: title,
      description: summary,
    })
  } else if (type == 'file') {
    if (filePath == '') {
      fail('filePath 不能为空')
      return
    }
    let path: string = UTSHarmony.getResourcePath(filePath) ?? ''
    let ext: string = path.split('.').pop()?.toLowerCase() ?? ''
    let utdTypeId = utd.getUniformDataTypeByFilenameExtension('.' + ext, utd.UniformDataType.FILE)
    shareData = new systemShare.SharedData({
      utd: utdTypeId,
      uri: fileUri.getUriFromPath(path),
      title: title,
      description: summary,
    })
  } else if (type == 'link') {
    let content = (summary != '' ? summary + '\n' : '') + (href != '' ? href : '')
    shareData = new systemShare.SharedData({
      utd: utd.UniformDataType.HYPERLINK,
      title: title,
      content: href,
      description: summary,
      thumbnail: new Uint8Array()
    })
  } else {
    let content = summary != '' ? summary : href
    shareData = new systemShare.SharedData({
      utd: utd.UniformDataType.TEXT,
      title: title,
      content: content,
      description: '',
      thumbnail: new Uint8Array()
    })
  }

  let controller: systemShare.ShareController = new systemShare.ShareController(shareData!)
  const ctx: common.UIAbilityContext = uiContext.getHostContext() as common.UIAbilityContext
  controller.show(ctx, {
    selectionMode: systemShare.SelectionMode.SINGLE,
    previewMode: systemShare.SharePreviewMode.DEFAULT,
  }).then(() => {
    success()
  }).catch((error: BusinessError) => {
    fail(error?.message ?? '分享失败')
  })
}
