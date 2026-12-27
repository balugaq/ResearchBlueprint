# AGENTS.md — ResearchBlueprint 操作契约

> 本文件是 AI 编程助手与本仓库开发者的操作契约。所有改动（代码、构建、文档）均须遵守本文约定；
> 当本文与代码冲突时，以代码为准并更新本文。

## TL;DR

1. 本仓库是 **Minecraft Paper/Spigot + Slimefun4 附属插件**（Java 21 / Gradle Kotlin DSL / Shadow），改动必须通过 `gradle clean build` 验收后才能提交。
2. 日志走 `Debug` 工具类，**禁止**新增 `System.out.println`；**禁止**改动已注册的 Slimefun 物品 ID 与配置键名；**禁止** `git push -f`。
3. 直接在 `master` 开发；提交信息遵循 Conventional Commits。

---

## 1. 项目身份与边界

| 维度 | 事实 |
| --- | --- |
| 定位 | Slimefun4 附属插件：把 Slimefun 研究做成可配置的研究蓝图物品，右键蓝图解锁研究；另有研究解锁券拦截普通研究解锁 |
| 入口类 | `com.balugaq.rb.implementation.ResearchBlueprintPlugin`（`extends JavaPlugin implements SlimefunAddon`） |
| 版本目标 | Java 21 编译、`spigot-api 1.20.1`、`Slimefun4 2025.1`、`api-version: 1.20` |
| 版本来源 | `gradle.properties` 的 `version`，经 `processResources` 注入 `plugin.yml` 的 `${version}` |
| 硬依赖 | `plugin.yml`: `depend: [Slimefun]`；`softdepend`: `SlimeCustomizer`、`RykenSlimeCustomizer`、`RykenSlimefunCustomizer` |
| AI 职责 | 功能代码、Bug 修复、构建/CI、文档 |

### 1.1 包地图

| 包 | 职责 |
| --- | --- |
| `api.cfgparse.annotations` | 配置模型注解：`@Key`、`@Required`、`@IDefaultValue`、`IParsable`（反射出 `fieldNames()`） |
| `api.cfgparse.parser` | `ConfigurationParser.parse(section, clazz)`：按 `@Key` 注解把 `ConfigurationSection` 反射构造成配置对象，缺省值走 `IDefaultValue` |
| `implementation` | `ResearchBlueprintPlugin`（主类）、`ConfigManager`（默认配置合并 + `getRBLevels()` / `isDebug()`）、`Debug`（日志）、`Keys`（`NamespacedKey` 工厂） |
| `implementation.command` | `ResearchBlueprintCommand`：`/rb <identifier>` 按 `blueprints` 表发蓝图；`/rbcallback` 由解锁券注册 |
| `implementation.initialization` | `ResearchConfigurations`（`configurations` 列表 + `byIdentifier` 索引）与 `parts.*` 配置模型（`ResearchConfiguration`、`Blueprint`、`Permissions`、`BindItems`、`Regex`、`Items`、`Excludes`、`BypassPlayers`、`BindSubcommands`、`ResearchType`、`Scope`/`ScopeType`） |
| `implementation.slimefun` | `Groups` / `HiddenItemGroup`（隐藏物品组 `rb:hidden`）、`Items`（注册解锁券）、`CustomResearchBlueprintApplier`（监听 `SlimefunItemRegistryFinalizedEvent`，生成 Research 与蓝图物品）、`ResearchBlueprint`（蓝图物品本体）、`ResearchHandler`（右键解锁逻辑）、`ResearchUnlockTicket`（解锁券 + `PlayerPreResearchEvent` 监听 + `/rbcallback`） |
| `util` | `SlimefunRegistryUtil`：`onDisable` 时按 `getAddon()` 反注册本插件注册的物品与物品组 |

---

## 2. 技术栈与项目结构

- **构建**：Gradle Kotlin DSL + Shadow（`minimize()`，重定位 `net.wesjd.anvilgui` → `com.balugaq.jeg.libraries.anvilgui`）；`defaultTasks("clean", "build")`；产物 `build/libs/ResearchBlueprint-<version>.jar`。
- **依赖仓库**：Maven Central、PaperMC、Spigot snapshots、JitPack。依赖坐标集中在 `gradle/libs.versions.toml`。
- **依赖作用域**：`spigot-api` / `Slimefun4` / `bstats-bukkit` / `findbugs:annotations` / `lombok` 为 `compileOnly`；`org.jetbrains:annotations` 为 `implementation`（随产物打包）。
- **配置**：`src/main/resources/config.yml`（`UNREACHABLE-LEVELS`、`researches`）。`ConfigManager.setupDefaultConfig()` 逐键合并默认值，已存在的键不覆盖。
- **日志**：`Debug.log(...)` 写控制台，`Debug.debug(...)` 受 `config.yml` 的 `debug` 开关控制，`Debug.trace(e)` 打印带报错指引的堆栈，`Debug.sendMessage(player, ...)` 发给玩家。不要新增 `System.out.println`。
- **启动顺序**（`onEnable()`）：`instance = this` → `saveDefaultConfig()` → `ConfigManager` → `ConfigurationParser.parse` 解析 `researches` → 填 `ResearchConfigurations.byIdentifier` → `Groups.setup()` → `Items.setup()`（注册解锁券）→ 注册 `CustomResearchBlueprintApplier` → 绑定 `/rb`。研究本身在 Slimefun 触发 `SlimefunItemRegistryFinalizedEvent` 时生成。
- **禁用顺序**（`onDisable()`）：`SlimefunRegistryUtil.unregisterItems(this)` → `unregisterItemGroups(this)` → 清空命令执行器 → 置空 `configManager` 与 `instance`。
- **CI**：`.github/workflows/build.yml`（JDK 21，push/PR 到 `master`）、`release.yml`（`gradle.properties` 版本变更时打 `v<version>` tag）、`test-compatibility.yml`（矩阵 `1.20.1,26.2`）。

---

## 3. 决策树

### 3.1 新增 / 修改研究配置

- **新增配置字段**：在 `implementation.initialization.parts` 对应类加 `@Key("kebab-case")` 字段，并同步 `config.yml` 示例；需要缺省值就实现 `IDefaultValue<T>`。
- **新增枚举取值**：`ResearchType` / `Scope` / `ScopeType` / `Permissions.Type` 的取值直接对应 YAML 字符串（解析器按小写/大写归一），改枚举名会破坏既有存档配置。
- **研究生成**：全部在 `CustomResearchBlueprintApplier.load(SlimefunItemRegistryFinalizedEvent)` 里完成：按 `bind-items` 匹配 → `excludes` 剔除 → `generateResearches(...)` 按 `ResearchType` 注册 `Research` → `generateSlimefunInstances(...)` 生成蓝图物品 `RESEARCH_BLUEPRINT_<IDENTIFIER>`。
- **研究 ID**：`getResearchId(identifier)` 用 `BASE_HASH = 5017` 的稳定哈希，改动会改变已注册研究的 ID，禁止随意修改。
- **蓝图物品**：`ResearchBlueprint` 以 `RecipeType.NULL` 注册在隐藏组 `Groups.hidden`，identifier 存在 PDC 的 `rb:identifier` 键（`ResearchBlueprint.IDENTIFIER_KEY`）。

### 3.2 蓝图使用 / 权限

- **右键行为**：`ResearchHandler.handleResearch(event, configuration)`：`hasPermission` → `research` → `consumeBlueprint`。创造模式不消耗蓝图。
- **权限判定**：`ResearchHandler.hasPermission` 按 `Permissions.Type` 分支；`nodes` 为空或为默认哨兵值时不限制。新增权限类型时在 `enum Type` 与 switch 两处同步加。
- **`research_all` / `research_any`**：前者一次解锁 `researches.get(identifier)` 里全部研究；后者遍历找到第一条未解锁的研究，走 `research.unlock(player, skipLearningAnimation)` 后返回。

### 3.3 解锁券

- `ResearchUnlockTicket` 在 `register(addon)` 里额外注册监听器并接管 `rbcallback` 命令。
- `PlayerPreResearchEvent`（`ignoreCancelled = true`）发现背包有解锁券 → 取消事件 → `unlockAsync` 发可点击聊天按钮；`/rbcallback true|false <randId>` 在 120 秒有效期内确认/取消，确认后消耗一张券并走 `Research.unlock(...)` 回调打开物品组界面。
- 物品 ID `YUNAMING_RESEARCH_TOURUYA_IS_AI` 已存在于玩家存档，**禁止改动**。

### 3.4 依赖与构建

- **新增 Maven 依赖**：写入 `gradle/libs.versions.toml`，在 `build.gradle.kts` 用 `libs.xxx` 引用；服务端提供的用 `compileOnly`，需要进产物的用 `implementation`。
- **版本变更**：只改 `gradle.properties` 的 `version`；`plugin.yml` 必须保持 `${version}`。
- **构建失败**：读报错定位后重跑，禁止 `--offline` / `-x test` 绕过。

---

## 4. 红线

1. **禁止改动物品 ID**（`YUNAMING_RESEARCH_TOURUYA_IS_AI`、`RESEARCH_BLUEPRINT_<ID>`）与 PDC 键（`rb:identifier`）——会破坏玩家存档与已发蓝图。
2. **禁止修改 `getResearchId` 的哈希算法**（`BASE_HASH` / `* 31` / `% Integer.MAX_VALUE`）。
3. **禁止 `git push -f` 或改写共享历史**。
4. **禁止未构建验证就提交**。
5. **禁止把 `${version}` 写死进 `plugin.yml`**。
6. **禁止在 `onDisable` 中删除 `SlimefunRegistryUtil` 的反注册逻辑**，重载时会残留幽灵物品。

---

## 5. 质量规范

- 跟随现有代码风格（4 空格、`@NotNull` / `@Nullable`、中文玩家提示与日志）。
- 每个改动保持「能编译、能运行」；不留死代码与未使用 import。
- 注释只写「为什么」，不复述「做了什么」。

---

## 6. 常用命令

| 场景 | 命令 |
| --- | --- |
| 标准验收 | `gradle clean build` |
| 增量编译 | `gradle compileJava` |
| 打 fat jar | `gradle shadowJar`（`build` 已依赖） |
| 产物 | `build/libs/ResearchBlueprint-<version>.jar` |

---

## 7. Git 工作流

- 分支：`master`；提交信息用 Conventional Commits（`feat:` / `fix:` / `docs:` / `refactor:` / `chore:`）。
- 提交前自检：`gradle clean build` 通过；未触碰第 4 节红线；只提交相关文件（不提交 `build/`、`.gradle/`）。
