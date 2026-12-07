# HyperStatus (开发版骨架)

面向 Redmi K80 Pro / HyperOS 4 / Android 17 的按应用沉浸式隐藏状态栏 LSPosed 模块原型。

## 当前实现
- 独立设置界面：列出可启动应用，勾选目标应用。
- 总开关与配置 Provider。
- LSPosed legacy API hook `Activity.onResume`，目标应用进入前台后请求隐藏状态栏。
- Android 11+ 使用 `WindowInsetsController.hide(statusBars())`，旧版本使用沉浸式 flags。
- 不主动隐藏导航栏。

## 构建
1. 使用 Android Studio 打开项目根目录。
2. 安装 Android SDK Platform 36 和 JDK 17。
3. 等 Gradle Sync 完成后，Build > Build APK(s)。
4. 安装 APK。
5. 在 LSPosed 中启用 HyperStatus，作用域勾选需要隐藏状态栏的应用。
6. 在 HyperStatus 中勾选相同应用并保存。
7. 强制停止并重新打开目标应用。

## 重要限制
这是未经 Redmi K80 Pro / HyperOS 4 / Android 17 实机验证的开发原型，不是已验证的正式版。Android 版本、HyperOS 对窗口 Insets 的二次管理、应用自身的 edge-to-edge 实现，都可能导致部分应用重新显示状态栏或内容布局异常。某些应用若自行控制 WindowInsets，可能需要单独适配。

LSPosed 作用域和应用内列表需要同时勾选。首次测试请只选择一个普通应用；保留系统设置、桌面、SystemUI 等系统组件不在作用域中。若出现异常，在 LSPosed 禁用模块并重启目标应用即可恢复。

## 权限与隐私
模块通过本地 ContentProvider 读取本机应用选择配置，不联网、不上传应用列表。Provider 为导出状态以供其他应用进程读取；原型未加入签名级访问控制，因此请勿将此原型作为高安全要求的正式发行版。
