# Resource Pack Presets（资源包预设）

一个 Fabric 客户端 mod：在**原版资源包界面**里直接保存和应用最多 3 个资源包预设，
完整还原每个预设中资源包的启用状态与顺序。

- Minecraft：**1.21.11**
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
- 打开界面时，若当前资源包状态与某个预设**完全一致**（内容与顺序都相同），
  下拉框会自动停在那个预设上，直接显示「你现在用的是预设几」；
  没有匹配项时默认停在预设 1。

- **保存**：把当前界面里「已选」列表的完整状态（包括顺序）存进当前选中的槽位。
  存完下拉框会显示 `预设 N（包数）`。
- **应用**：把该槽位保存的顺序原样恢复到界面中，并立即按原版「完成」按钮的流程生效
  （写入 options.txt、重载资源包、返回选项界面）。空槽位的按钮是灰的。
- 原版隐藏的内置包（`vanilla`、`fabric` 等固定包）也会一并记录并还原；
  预设里已删除的资源包会被自动跳过。

配置文件：`.minecraft/config/resource-pack-presets.json`（3 个槽位，`null` 表示空）。

## 布局说明（对其他 UI mod 的影响）

控件通过 `@Inject(at = TAIL)` 加在原版 `PackScreen#init` 的末尾，
只新增 3 个 widget，用绝对坐标贴在 45px 高的页头右侧空白处——
原版的标题、提示文字、搜索框、两个列表和底部按钮都不受影响，
也不会与 ModMenu 等常见 UI mod 的注入点冲突。

## 构建

```bash
./gradlew build        # 产物在 build/libs/resource-pack-presets-<版本>.jar
```

需要 JDK 25 来运行 Gradle（Fabric Loom 1.18 的要求），编译产物目标为 Java 21。
Gradle wrapper 的下载地址已指向腾讯镜像，国内环境无需代理。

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
```

保存/应用都走原版链路：`organizer`（界面状态）→ `apply()` → 写回
`ResourcePackManager` → `GameOptions.refreshResourcePacks`（写 options.txt，
内容有变化才触发 reload）。因此顺序还原与原版「完成」按钮完全一致。
