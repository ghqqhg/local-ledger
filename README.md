# LocalLedger · 本地记账

一个完全离线、数据仅保存在本机的 Android 记账应用。使用原生 Android 组件和 SQLite，不依赖第三方库，也不申请网络权限。

## 功能

- **收入 / 支出 / 余额** 三个页面
- 新增、编辑、删除记账记录
- 按类型、开始日期和结束日期筛选记录，并显示筛选结果的合计
- 类型管理：新增、修改和删除类型；删除类型后，历史记录保留原类型名称
- 余额页：设置初始余额和起始日期，自动计算当前余额
  - 当前余额 = 初始余额 + 起始日期后的收入 − 支出
- 金额使用 `BigDecimal` 存储和计算，界面最多保留两位小数
- 所有数据保存在应用私有的 SQLite 数据库 `ledger.db` 中

## 环境要求

- Android 8.0（API 26）及以上
- JDK 17+
- Android SDK Platform 37、Build-Tools 37
- Gradle 8.14（Android Gradle Plugin 8.10.1）

## 构建

```bash
./gradlew assembleDebug
```

Windows 下也可以使用：

```bat
gradlew.bat assembleDebug
```

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。也可以直接用 Android Studio 打开项目。

> `work/debug.keystore` 是普通的调试签名密钥（`androiddebugkey`），仅用于 debug 构建，请勿将其用于发布。

## 项目结构

```text
.
├── build.gradle                  # 根构建脚本
├── settings.gradle               # 模块配置
├── app/
│   ├── build.gradle              # 应用模块配置
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/local/ledger/
│       │   └── MainActivity.java # 界面、交互和内置 SQLite 数据库逻辑
│       └── res/                  # 主题、图标资源
└── work/debug.keystore           # 调试签名密钥
```

## 数据说明

数据库包含 `types`（类型）、`records`（记录）和 `balance_config`（余额设置）三张表。应用不包含云同步、导入导出或数据备份功能，卸载应用或清除应用数据会删除本地账本。
