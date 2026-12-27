# ResearchBlueprint

Slimefun 附属插件：把 Slimefun 的研究（Research）变成可获得的「研究蓝图」物品。玩家右键使用蓝图即可解锁对应研究，也可以用「研究解锁券」在解锁研究时消耗背包里的券代替正常研究流程。

## 功能

- **按配置生成研究**：在 `config.yml` 的 `researches` 下逐项声明，每项独立开关、独立类型（`research_any` 为一个物品生成一条研究，`research_all` 为全部匹配物品生成一条研究）。
- **按范围绑定物品**：通过 `bind-items` 用「精确值」或「正则」匹配 Slimefun 物品，匹配维度 `scope` 支持 `addon`（附属插件名）/ `name`（物品名）/ `id`（物品 ID）/ `color_stripped_name`（去色物品名），正则支持 `include` / `exclude`，并可用 `excludes` 按 ID 排除。
- **使用蓝图解锁**：右键蓝图 → 校验权限 → 解锁研究 → 消耗蓝图（创造模式不消耗）。
- **权限控制**：`permissions.type` 支持 `include_any` / `include_all` / `exclude_any` / `exclude_all`。
- **获取蓝图**：管理员用 `/rb <蓝图 identifier>` 领取。
- **研究解锁券**：拦截 Slimefun 的研究解锁事件，若背包里有解锁券（`YUNAMING_RESEARCH_TOURUYA_IS_AI`）则弹出「取消 / 确认」可点击聊天按钮，确认后消耗一张券解锁该研究（`/rbcallback` 处理回调）。

## 前置

- Java 21+
- Paper / Spigot 1.20.1+（`api-version: 1.20`）
- [Slimefun4](https://github.com/SlimefunGuguProject/Slimefun4)（`plugin.yml` 中为硬依赖 `depend: [Slimefun]`）
- 可选：`SlimeCustomizer` / `RykenSlimeCustomizer` / `RykenSlimefunCustomizer`（`softdepend`）

## 安装

1. 把 `ResearchBlueprint-<version>.jar` 放进服务端 `plugins/` 目录。
2. 启动一次服务端生成 `plugins/ResearchBlueprint/config.yml`。
3. 按下方说明编辑 `researches` 配置，重启服务端。

## 配置示例

```yaml
UNREACHABLE-LEVELS: 9999999   # 生成研究时使用的等级消耗
researches:
  class1:
    identifier: class1        # 蓝图唯一标识，也是 /rb 的参数
    enabled: true
    research-type: research_any   # research_any / research_all
    blueprint:
      material: book
      name: "Level 1 Research Blueprint"
      lore:
        - "&7This is a research blueprint"
    bypass-players:
      names: []               # 这些玩家上线时自动解锁
    permissions:
      type: exclude_any       # include_any / include_all / exclude_any / exclude_all
      nodes: []
    bind-subcommands:
      subcommands:
        - "level1"            # /rb level1 可领取该蓝图
    bind-items:
      regex:
        group1:
          scope-type: include
          scope: addon        # addon / name / id / color_stripped_name
          value: ".*"
      items:
        group1:
          scope: id
          value:
            - ntw_crafting_blueprint
      excludes:
        value: []
```

> 默认配置里用于占位的超长字符串（`AVeryVeryLongLongLongString...`）是「不匹配任何玩家 / 任何物品」的哨兵值，保留即可。

## 命令

| 命令 | 说明 |
| --- | --- |
| `/rb <蓝图 identifier>`（别名 `/researchblueprint`） | 管理员（OP）领取对应研究蓝图 |
| `/rbcallback <true\|false> <请求 ID>` | 研究解锁券弹出的确认 / 取消按钮回调，由聊天按钮自动调用 |

## 构建

```bash
./gradlew clean build
```

产物在 `build/libs/ResearchBlueprint-<version>.jar`。版本由 `gradle.properties` 的 `version` 字段统一管理，并与 `plugin.yml` 的 `${version}` 占位符联动。依赖坐标集中在 `gradle/libs.versions.toml`。

### 依赖升级适配

| 依赖 | 升级前 | 升级后 | 原因与代码适配 |
| --- | --- | --- | --- |
| Slimefun4 | `b39097e015` | `2025.1` | 原 JitPack 构建号已 404；升级后源码无需改动即可编译（仅 `ResearchUnlockTicket` 有弃用提示） |
| bStats | `3.0.2` | `3.2.1` | 统一版本；源码未调用 bStats，minimize 后产物中不包含 |
| Lombok | `1.18.34` | `1.18.48` | 旧版在 JDK 26 上注解处理器初始化失败 |

## 兼容性

CI 会按 `1.20.1` 与 `26.2` 两个 Paper 版本做启动兼容性测试，构建使用 JDK 21。

## 反馈

问题与建议：<https://github.com/balugaq/ResearchBlueprint/issues>

## 许可

MIT License，见 [LICENSE](LICENSE)。
