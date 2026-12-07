# Resource Pack Presets（资源包预设）

一个 Fabric 客户端 mod：在**原版资源包界面**里直接保存和应用最多 3 个资源包预设，
完整还原每个预设中资源包的启用状态与顺序。

- Minecraft：**1.20.4 ~ 1.21.11**（每个版本单独一个 jar，文件名带 MC 版本号）
- Fabric Loader：≥ 0.17.0（不需要 Fabric API）
- 只是一个客户端 mod，纯 mixin 实现，不修改/不重建任何原版窗口

## 使用方法

打开「选项 → 资源包」，界面**右上角**会多出一组原生控件：

```
┌────────────────────────────┐
│      预设 1（空） ▾         │  ← 下拉框：切换 预设 1 / 2 / 3
│     [保存]     [应用]       │  ← 保存当前选择到该槽位 / 应用该槽位
│   （原有的搜索框等不动）     │
├──────────────┬─────────────┤
│   可用        │   已选      │
```

- 下拉框与下面两个按钮左右边缘对齐（整体 120px：58 + 4 + 58）。
- 打开界面时，下拉框会自动停在「你现在正在用的那个预设」上。
  匹配前会先从两边剔除**不参与身份判定**的包：
  - **服务器资源包**（id 以 `server/` 开头）——只在连着服务器时存在，
    断开后就不在列表里了；这也是最常见的「明明用了预设 2 却显示预设 1」的原因；
  - **当前不存在的包**（已从磁盘删除、来自已结束的服务器会话）；
  - **固定包**（`vanilla`、`fabric` 等永远启用、玩家无法调整顺序的包）。

  然后：
  - 先按**顺序完全一致**匹配；顺序对不上但资源包集合相同也算匹配；
  - 几个预设内容相同时，优先显示**上一次保存/应用**的那个；
  - 都对不上（比如你手动改动了资源包）时，显示「自定义（未保存）」，
    而不是假装你在用预设 1。此时「保存」「应用」按钮为灰，
    先在下拉框里选一个槽位再操作。
- 界面里手动勾选/拖动资源包后，下拉框会立刻跟着变（切到「自定义」或
  切到匹配上的预设），不会一直停在旧值。

- **保存**：把当前界面里「已选」列表的完整状态（包括顺序）存进当前选中的槽位。
  存完下拉框会显示 `预设 N（包数）`。
- **应用**：把该槽位保存的顺序原样恢复到界面中，并立即按原版「完成」按钮的流程生效
  （写入 options.txt、重载资源包、返回选项界面）。空槽位的按钮是灰的。
- 原版隐藏的内置包（`vanilla`、`fabric` 等固定包）和服务器资源包也会一并记录；
  应用时已不存在的包会被自动跳过，但**不会**因此改写槽位内容——
  这样服务器包下次连上服务器时仍然能恢复。

配置文件：`.minecraft/config/resource-pack-presets.json`
（`presets` 为 3 个槽位，`null` 表示空；`active` 记录上次保存/应用的槽位，`-1` 表示未知）。

## 布局说明（对其他 UI mod 的影响）

控件通过 `@Inject(at = TAIL)` 加在原版 `PackScreen#init` 的末尾，
只新增 3 个 widget，用绝对坐标贴在 45px 高的页头右侧空白处——
原版的标题、提示文字、搜索框、两个列表和底部按钮都不受影响，
也不会与 ModMenu 等常见 UI mod 的注入点冲突。

## 构建

```bash
./gradlew build                  # 默认 1.21.11
./gradlew build -Pmc=1.20.4      # 指定 Minecraft 版本
```

产物在 `build/libs/resource-pack-presets-<mod 版本>+<MC 版本>.jar`。

需要 JDK 25 来运行 Gradle（Fabric Loom 1.18 的要求）；1.20.4 的产物目标为
Java 17，其余为 Java 21。Gradle wrapper 的下载地址已指向腾讯镜像，国内环境无需代理。

支持的版本与各自用到的 Yarn 映射都固定在 `build.gradle` 的 `SUPPORTED` 表里，
加新版本只需要在那里加一行。

## 多版本适配

同一份源码覆盖 1.20.4 ~ 1.21.11，版本相关的差异全部隔离在 `src/compat/` 下，
构建时按 `-Pmc` 只编译其中一个目录（每个目录都提供 `PackCompat` 与 `WidgetCompat`）：

| 目录 | 适用版本 | 差异 |
|---|---|---|
| `src/compat/1.20.4` | 1.20.4 | `ResourcePackProfile#isRequired()` 还不存在；`CyclingButtonWidget.builder` 只有单参数重载 |
| `src/compat/1.20.5-1.21.10` | 1.20.5 ~ 1.21.10 | `isRequired()` 可用；`builder` 仍是单参数重载，初始值用 `setValue` 补上 |
| `src/compat/1.21.11` | 1.21.11 | `builder` 改成双参数重载，`initially()` 被移除 |

另外 `PackScreen#updatePackLists` 在 1.21.9 才多出一个参数，
而 `ResourcePackOrganizer.AbstractPack` 在 1.20.4 是 private，
所以注入的回调刻意不声明任何目标方法参数（Mixin 只会传入回调声明了的参数）。

## 许可

[MIT](LICENSE)

## 代码结构

```
src/main/java/com/rppresets/
├── ResourcePackPresetsClient.java   # 入口（仅日志）
├── Preset.java                      # 预设 = 有序的资源包 id 列表
├── PresetStore.java                 # config JSON 读写（Gson）
└── mixin/
    ├── PackScreenMixin.java         # 界面注入 + 保存/应用逻辑
    └── ResourcePackOrganizerAccessor.java  # 暴露 organizer 的启用列表

src/compat/<时代>/java/com/rppresets/compat/
├── PackCompat.java                  # ResourcePackProfile 的版本差异
└── WidgetCompat.java                # CyclingButtonWidget.builder 的版本差异
```

保存/应用都走原版链路：`organizer`（界面状态）→ `apply()` → 写回
`ResourcePackManager` → `GameOptions.refreshResourcePacks`（写 options.txt，
内容有变化才触发 reload）。因此顺序还原与原版「完成」按钮完全一致。
