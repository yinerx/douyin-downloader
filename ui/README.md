# NSH 试验

这一支把界面和解析移到 `ui/` 的 TSX。Kotlin 的 namespace 仍是 `com.yiner.videodownloader`。release 的 applicationId 不变；debug 加后缀 `.nsh`，装出来是 `com.yiner.videodownloader.nsh`，桌面名称是「视频下载 NSH」，可以和正式版 1.3.0 并排安装。版本号仍是 1.3.0，不发布。

## 构建时公钥怎样进 APK

签名密钥是一次性的，只放在本机 `.nsh-cache/v0.8.1/keys/`，不提交。`root.secret` 和 `release.secret` 都在这个目录里。

`./gradlew assembleDebug` 会：

1. 若密钥还不存在，运行 `nsh keygen` 生成 root 和 release 两把密钥。
2. `nsh certify --apps com.yiner.videodownloader --apps com.yiner.videodownloader.nsh` 给 release 密钥出证。证书允许签这两个应用编号。`nsh.json` 里的包编号仍是 `com.yiner.videodownloader`。NshTrust 核对的是这个编号，不是 Android 的 applicationId，所以 debug 这个 `.nsh` 应用用同一把根公钥就能打开这份包。
3. `nsh publish` 写出 `.nsh-cache/v0.8.1/spike.nshpkg`。
4. 把 `root.pub` 的那一行文本复制到 `app/build/generated/nshTrust/nsh-trust/root.pub`。这个目录是 assets 源目录，所以它会成为 APK 里的 `assets/nsh-trust/root.pub`。

应用启动时读这份公钥，交给 `NshTrust.addRoot`。这就是钉死的信任根。换一把根密钥必须重新打包 APK，因为公钥在安装包里，不在之后下载的 `.nshpkg` 里。

正式迁移时应把长期使用的 `root.pub` 放进仓库，把 `root.secret` 离线保存，只在出包的机器上放 `release.secret`。这一支故意每次在缓存里生成一次性密钥，避免把私钥提交上去。因此这一支打出来的 APK 只能验同一轮构建写出的 `spike.nshpkg`。

## 怎样试签名包

验签失败、文件不存在或公钥缺失时，界面会改跑 APK 里的 `assets/nsh`。

```sh
adb push .nsh-cache/v0.8.1/spike.nshpkg /sdcard/Android/data/com.yiner.videodownloader.nsh/files/spike.nshpkg
```

也可以在启动 Intent 里加 extra `nshpkg`，值为本机文件路径。`MainActivity` 在界面线程之外调用 `NshTrust.openPackage`，成功后再 `NshView.runPackage`。
