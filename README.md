# Hitmux DungeonPlugin

<div align="center">

**高级地下城挑战系统 | Advanced Dungeon Challenge System**

适用于 Minecraft 1.21.1+ (Purpur/Paper)

[![Version](https://img.shields.io/badge/version-1.0.0-blue.svg)](https://github.com/yourusername/DungeonPlugin/releases)
[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://openjdk.org/)
[![License](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)

[功能特性](#功能特性) • [安装](#安装) • [配置](#配置) • [命令](#命令) • [常见问题](#常见问题)

</div>

---

## 📖 项目简介

DungeonPlugin 是一个为 Minecraft 服务器设计的高级地下城挑战系统。玩家可以进入独立的副本世界，击败怪物，完成挑战，并根据完成时间获得分级奖励。

### ✨ 核心亮点

- 🌍 **独立副本实例** - 每个玩家拥有独立的挑战世界，互不干扰
- ⏱️ **计时与评分** - 根据剩余时间分级奖励（S/A/B/C 等级）
- 🎁 **丰富奖励系统** - 首通奖励、重复通关奖励、物品+命令双重奖励
- 🗡️ **灵活的战斗配置** - 支持原版怪物和 MythicMobs 自定义怪物
- 🔒 **前置解锁机制** - 设置地下城挑战顺序，循序渐进
- 🏰 **多层地下城** - 支持上下两层设计，增加挑战深度
- ⚡ **增益效果系统** - 挑战前从预设增益中三选一
- 💾 **数据安全保障** - 多层次保护，物品永不丢失
- 🛡️ **完善的错误处理** - 服务器崩溃、玩家离线等边界情况全面覆盖

---

## 🎮 功能特性

### 核心功能

#### 1. 地下城世界管理
- 管理员可创建多个独立命名的地下城世界
- 依赖 Multiverse-Core 实现多世界管理
- 支持调整世界边界大小
- 管理员可在模板世界中自由建筑

#### 2. 玩家状态管理
- 进入地下城后自动切换为冒险模式
- 离开地下城后恢复原有游戏模式
- 自动保存并恢复玩家状态

#### 3. 战斗系统
- 进入地下城后自动生成指定怪物
- 实时追踪击杀进度
- 击败所有怪物即为胜利
- 支持原版怪物和 MythicMobs 自定义怪物

#### 4. 计时与奖励系统
- 进入地下城自动开始倒计时
- 击败所有怪物后停止计时
- 根据剩余时间分级奖励（S/A/B/C 等）
- 区分首次通关和重复通关，给予不同奖励
- 奖励在离开地下城世界后发放

#### 5. 物品准备系统
- 玩家通过命令查看可进入的地下城列表
- 通过命令指定携带的物品槽位进入地下城
- 进入地下城后仅保留指定槽位的物品
- 物品槽位数量由管理员配置

#### 6. 前置解锁系统
- 管理员可配置地下城挑战顺序
- 必须完成前置地下城才能解锁下一个
- 防止玩家跳过难度进度

#### 7. 多层地下城
- 可选配置上下两层
- 两层可设置不同怪物
- 计时在层间继承（不重置）
- 击败当前层所有怪物后自动传送到下一层

#### 8. 增益效果系统
- 进入地下城后可从3个管理员预设的增益中选择1个
- 通过命令选择增益效果
- 增益效果示例：伤害增加、生命提升、速度提升等

#### 9. 失败物品返还机制
- 挑战失败后（死亡/超时/离线）自动返还物品
- 物品返还到玩家原背包位置
- 若位置被占用则放入空位
- 若背包满则掉落在玩家脚下

---

## 📦 安装

### 系统要求

| 项目 | 要求 |
|------|------|
| **服务器核心** | Purpur 1.21.1+ 或 Paper 1.21.1+ |
| **Java 版本** | Java 21 或更高 |
| **必需插件** | Multiverse-Core 4.3.12+，不能是5.x版本 |
| **可选插件** | MythicMobs 5.6+, Vault 1.7+ |

### 依赖插件

#### 必需依赖

- **[Multiverse-Core](https://dev.bukkit.org/projects/multiverse-core/files/4744018/)** 4.3.12+
  - 用于多世界管理和副本创建
  - ⚠️ **注意**: 请使用 4.3.x 系列版本，5.x 版本 API 不兼容

#### 可选依赖

- **[MythicMobs](https://www.spigotmc.org/resources/mythicmobs.5702/)** 5.6+
  - 启用自定义怪物支持
  - 可在地下城配置中使用 `mythic:MobName` 格式

- **[Vault](https://www.spigotmc.org/resources/vault.34315/)** 1.7+
  - 启用经济系统奖励
  - 可在奖励命令中使用经济指令

### 安装步骤

1. **安装依赖插件**
   ```bash
   # 下载并安装 Multiverse-Core
   wget https://dev.bukkit.org/projects/multiverse-core/files/latest
   mv multiverse-core-*.jar plugins/
   ```

2. **安装 DungeonPlugin**
   ```bash
   # 将插件JAR放入plugins文件夹
   cp DungeonPlugin-1.0.0.jar server/plugins/
   ```

3. **启动服务器**
   ```bash
   # 首次启动会生成默认配置文件
   java -jar purpur-1.21.1.jar
   ```

4. **验证安装**

   服务器启动后，检查日志中是否有以下信息：
   ```
   [INFO] [Multiverse-Core] Enabling Multiverse-Core...
   [INFO] [DungeonPlugin] Found Multiverse-Core!
   [INFO] [DungeonPlugin] Configuration validation passed
   [INFO] [DungeonPlugin] DungeonPlugin has been enabled!
   ```

5. **配置地下城**

   编辑配置文件：
   ```bash
   nano plugins/DungeonPlugin/dungeons.yml
   ```

---

## ⚙️ 配置

插件启动后会在 `plugins/DungeonPlugin/` 目录下生成以下配置文件：

### 配置文件结构

```
plugins/DungeonPlugin/
├── config.yml          # 主配置文件
├── dungeons.yml        # 地下城定义
├── messages.yml        # 消息文本
└── playerdata/         # 玩家数据目录
    └── <uuid>.json     # 玩家进度数据
```

### config.yml - 主配置

```yaml
# 通用设置
general:
  debug: false          # 调试模式（输出详细日志）
  language: zh_CN       # 语言（目前仅支持中文）

# 死亡处理
death_handling:
  mode: "FAIL"          # 模式: FAIL(失败退出) | RESPAWN(原地复活) | SPECTATOR(观察者)
  keep_inventory: false # 是否保留物品
  fail_penalty:
    enabled: true       # 是否启用失败惩罚
    cooldown: 300       # 失败后冷却时间（秒）

# 副本管理
instance:
  copy_timeout: 60      # 世界复制超时时间（秒）
  cleanup_on_startup: true  # 启动时清理孤立副本
  delete_delay: 30      # 副本删除延迟（秒）

# 世界设置
world:
  default_border_size: 100  # 默认世界边界大小

# 怪物生成设置
monster:
  spawn_radius: 15      # 生成半径
  spawn_min_radius: 5   # 最小生成半径（环形生成）
  spawn_delay: 20       # 生成延迟（tick）
```

### dungeons.yml - 地下城定义

```yaml
dungeons:
  # 地下城ID（唯一标识）
  beginner_cave:
    # 基础信息
    display_name: "新手洞穴"
    description: "适合新手的简单地下城"
    world_name: "beginner_cave"     # 模板世界名称
    border_size: 100                # 世界边界大小
    time_limit: 300                 # 时间限制（秒）
    inventory_slots: 9              # 可携带物品槽位数

    # 单层怪物配置
    monsters:
      - type: ZOMBIE                # 原版怪物类型
        amount: 10                  # 数量
        name: "腐烂的僵尸"           # 自定义名称（可选）
        equipment:                  # 装备（可选）
          helmet: IRON_HELMET
          weapon: IRON_SWORD

      - type: SKELETON
        amount: 5

      # MythicMobs 怪物（需要安装MythicMobs插件）
      # - type: mythic:SkeletonKing
      #   amount: 1

    # 增益效果池（玩家3选1）
    buffs:
      - type: INCREASE_DAMAGE
        level: 1
        display_name: "力量强化"
      - type: RESISTANCE
        level: 1
        display_name: "护甲强化"
      - type: SPEED
        level: 2
        display_name: "迅捷移动"

    # 奖励配置
    rewards:
      # 首次通关奖励
      first_clear:
        S:
          time_threshold: 240       # 剩余时间≥240秒
          items:
            - "DIAMOND:5"           # 物品:数量
            - "EMERALD:10"
          commands:
            - "give {player} experience 1000"
        A:
          time_threshold: 180
          items:
            - "DIAMOND:3"
        B:
          time_threshold: 120
          items:
            - "DIAMOND:1"
        C:
          time_threshold: 0
          items:
            - "IRON_INGOT:10"

      # 重复通关奖励
      repeat_clear:
        S:
          time_threshold: 240
          items:
            - "DIAMOND:2"
        A:
          time_threshold: 180
          items:
            - "DIAMOND:1"

    # 前置条件（null表示无前置）
    prerequisite: null

  # 多层地下城示例
  advanced_tower:
    display_name: "进阶高塔"
    world_name: "advanced_tower"
    border_size: 150
    time_limit: 600
    inventory_slots: 18

    # 多层配置
    layers:
      enabled: true             # 启用多层
      upper:                    # 上层
        spawn_location: "0,100,0"
        monsters:
          - type: ZOMBIE
            amount: 15
      lower:                    # 下层
        spawn_location: "0,50,0"
        monsters:
          - type: SKELETON
            amount: 10
          - type: CREEPER
            amount: 5

    buffs: [...]
    rewards: [...]
    prerequisite: "beginner_cave"  # 必须先完成新手洞穴
```

### messages.yml - 消息文本

支持颜色代码 `&`，可自定义所有玩家消息：

```yaml
prefix: "&8[&6地下城&8] "

general:
  no_permission: "&c你没有权限执行此命令！"
  reload_success: "&a配置重载成功！"

session:
  entering: "&a正在进入地下城 &e{dungeon}&a..."
  locked: "&c此地下城尚未解锁！请先完成 &e{prerequisite}"
  cooldown: "&c你需要等待 &e{time} &c秒才能再次挑战！"

combat:
  monsters_spawned: "&c怪物已生成！共 &e{count} &c只！"
  all_cleared: "&a恭喜！你击败了所有怪物！"

result:
  victory: "&6=== 挑战成功 ==="
  grade: "&7评级：&e{grade}"
  # ... 更多消息
```

---

## 🎯 命令

### 玩家命令

| 命令 | 说明 | 权限 |
|------|------|------|
| `/dungeon list` | 查看可挑战的地下城列表 | `dungeon.enter` |
| `/dungeon enter <id> [槽位...]` | 进入地下城并指定携带物品 | `dungeon.enter` |
| `/dungeon buff <1\|2\|3>` | 选择增益效果（进入后） | `dungeon.enter` |
| `/dungeon leave` | 紧急退出地下城（失败处理） | `dungeon.enter` |
| `/dungeon stats` | 查看个人挑战统计 | `dungeon.enter` |

#### 命令示例

```bash
# 查看地下城列表
/dungeon list

# 不携带任何物品进入
/dungeon enter beginner_cave

# 携带快捷栏前3格物品进入
/dungeon enter beginner_cave 0 1 2

# 携带快捷栏前3格 + 背包前2格物品
/dungeon enter beginner_cave 0 1 2 9 10

# 选择第一个增益效果
/dungeon buff 1

# 查看个人统计
/dungeon stats
```

### 管理员命令

| 命令 | 说明 | 权限 |
|------|------|------|
| `/dungeon create <id> <世界名>` | 创建地下城模板世界 | `dungeon.admin` |
| `/dungeon delete <id>` | 删除地下城（含模板世界） | `dungeon.admin` |
| `/dungeon tp <id>` | 传送到模板世界（用于建筑） | `dungeon.admin` |
| `/dungeon setborder <id> <大小>` | 设置世界边界 | `dungeon.admin` |
| `/dungeon setspawn <id> [upper\|lower]` | 设置出生点 | `dungeon.admin` |
| `/dungeon reload` | 重载配置文件 | `dungeon.admin` |
| `/dungeon info <id>` | 查看地下城详细信息 | `dungeon.admin` |
| `/dungeon clearinstances` | 清理孤立副本 | `dungeon.admin` |

#### 管理员工作流程

```bash
# 1. 创建地下城模板世界
/dungeon create my_dungeon my_dungeon_world

# 2. 传送到模板世界进行建筑
/dungeon tp my_dungeon

# 3. 设置世界边界
/dungeon setborder my_dungeon 150

# 4. 设置玩家出生点（站在目标位置执行）
/dungeon setspawn my_dungeon

# 5. 编辑 dungeons.yml 配置怪物和奖励

# 6. 重载配置
/dungeon reload

# 7. 查看配置是否正确
/dungeon info my_dungeon
```

---

## 🔐 权限系统

### 权限节点

| 权限 | 说明 | 默认 |
|------|------|------|
| `dungeon.admin` | 管理员权限（包含所有子权限） | OP |
| `dungeon.enter` | 进入地下城权限 | 所有人 |
| `dungeon.reload` | 重载配置权限 | OP |
| `dungeon.manage` | 管理地下城权限 | OP |

### 权限组示例（LuckPerms）

```bash
# 普通玩家
/lp group default permission set dungeon.enter true

# VIP玩家（可能有额外权限）
/lp group vip permission set dungeon.enter true

# 管理员
/lp group admin permission set dungeon.admin true
```

---

## 📊 玩家数据

玩家数据保存在 `plugins/DungeonPlugin/playerdata/<uuid>.json`：

```json
{
  "uuid": "player-uuid",
  "name": "PlayerName",
  "completed_dungeons": [
    {
      "dungeon_id": "beginner_cave",
      "first_clear_time": 1700000000000,
      "best_time": 245,
      "best_grade": "S",
      "total_clears": 5
    }
  ],
  "unlocked_dungeons": ["beginner_cave", "advanced_tower"],
  "last_fail_time": {
    "beginner_cave": 1700000000000
  }
}
```

### 数据安全

- ✅ 自动保存到磁盘
- ✅ 服务器关闭时强制保存
- ✅ 玩家离线时保存进度
- ✅ 挑战失败时物品快照保存
- ✅ 下次登录自动恢复物品

---

## ❓ 常见问题

### 安装相关

<details>
<summary><b>Q: 插件无法启动，提示找不到 Multiverse-Core？</b></summary>

**A:** 请确保：
1. 已安装 Multiverse-Core 插件
2. Multiverse-Core 版本为 4.3.12 或更高（4.x系列）
3. Multiverse-Core 已成功启动（检查服务器日志）

如果使用 5.x 版本的 Multiverse-Core，请降级到 4.3.x 系列。
</details>

<details>
<summary><b>Q: 编译时出现"找不到符号"错误？</b></summary>

**A:** 确保：
1. 使用 Java 21 或更高版本
2. 运行 `./gradlew clean build` 重新构建
3. 检查网络连接（需要下载依赖）
</details>

### 使用相关

<details>
<summary><b>Q: 玩家进入地下城后物品消失了？</b></summary>

**A:** 这是正常行为。玩家进入地下城时：
1. 仅保留指定槽位的物品
2. 其他物品被临时保存
3. 离开地下城后会自动恢复

如果挑战失败，所有物品都会返还。
</details>

<details>
<summary><b>Q: 如何设置多层地下城？</b></summary>

**A:** 在 `dungeons.yml` 中：
1. 设置 `layers.enabled: true`
2. 配置 `layers.upper` 和 `layers.lower`
3. 分别设置每层的出生点和怪物
4. 玩家击败上层怪物后自动传送到下层
</details>

<details>
<summary><b>Q: 怪物生成失败怎么办？</b></summary>

**A:** 检查：
1. 怪物类型名称是否正确（大写，如 `ZOMBIE`）
2. 如果使用 MythicMobs，确保格式为 `mythic:MobName`
3. 查看启动日志中的配置验证警告
4. 确保模板世界已正确创建
</details>

<details>
<summary><b>Q: 如何调整奖励等级？</b></summary>

**A:** 在 `dungeons.yml` 的 `rewards` 部分：
- `time_threshold` 控制评级门槛（剩余时间）
- 数值越高评级越高
- 可以自定义 S/A/B/C/D 等任意等级
</details>

<details>
<summary><b>Q: 服务器崩溃后玩家物品会丢失吗？</b></summary>

**A:** 不会！插件有多层保护：
1. 物品快照保存到磁盘
2. 下次登录自动检测并恢复
3. 即使服务器异常关闭，物品也能找回

参见 [边界情况处理文档](BOUNDARY_CASES.md)。
</details>

### 性能相关

<details>
<summary><b>Q: 多人同时挑战会卡服吗？</b></summary>

**A:** 不会。每个玩家都有独立的副本世界：
- 副本创建是异步的
- 怪物生成是延迟的
- 世界复制有超时保护
- 建议配置合理的 `copy_timeout`
</details>

<details>
<summary><b>Q: 如何优化服务器性能？</b></summary>

**A:**
1. 保持模板世界尽可能小（删除不必要的区块）
2. 启用 `cleanup_on_startup` 自动清理孤立副本
3. 合理设置 `delete_delay` 延迟删除
4. 使用 SSD 硬盘提高世界复制速度
</details>

---

## 🛠️ 开发

### 构建项目

```bash
# 克隆仓库
git clone https://github.com/yourusername/DungeonPlugin.git
cd DungeonPlugin

# 编译插件
./gradlew clean build

# 生成的JAR位于
# build/libs/DungeonPlugin-1.0.0.jar
```

### 开发环境

- **Java**: OpenJDK 21
- **构建工具**: Gradle 8.5
- **IDE**: IntelliJ IDEA 推荐

### 项目结构

```
DungeonPlugin/
├── src/main/java/com/example/dungeon/
│   ├── DungeonPlugin.java          # 主类
│   ├── manager/                    # 管理器
│   │   ├── DungeonManager.java
│   │   ├── WorldManager.java
│   │   └── SessionManager.java
│   ├── session/                    # 会话
│   ├── combat/                     # 战斗
│   ├── reward/                     # 奖励
│   ├── inventory/                  # 物品管理
│   ├── buff/                       # 增益
│   ├── teleport/                   # 传送
│   ├── prerequisite/               # 前置
│   ├── data/                       # 数据
│   │   ├── ConfigManager.java
│   │   ├── ConfigValidator.java    # 配置验证
│   │   └── models/                 # 数据模型
│   ├── listener/                   # 事件监听
│   └── command/                    # 命令处理
├── src/main/resources/
│   ├── plugin.yml
│   ├── config.yml
│   ├── dungeons.yml
│   └── messages.yml
├── build.gradle.kts
├── CLAUDE.md                       # 开发规范
├── BOUNDARY_CASES.md              # 边界情况文档
├── PHASE4_SUMMARY.md              # Phase 4 总结
└── README.md                       # 本文件
```

### 技术栈

- **Paper API 1.21.1** - 服务器API
- **Multiverse-Core 4.3.12** - 多世界管理
- **Gson 2.10.1** - JSON处理（已打包）
- **MythicMobs 5.6** (可选) - 自定义怪物
- **Vault 1.7** (可选) - 经济系统


---

<div align="center">

**Made with ❤️ for Hitmux Community**

[⬆️ 返回顶部](#dungeonplugin)

</div>
