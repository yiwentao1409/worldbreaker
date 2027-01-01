# Worldbreaker Artifact（终焉裁决）

Minecraft 1.20.1 · Forge 47.x 神器模组。

## 物品

`worldbreaker:final_edge`（终焉裁决）

- 左键攻击：直接抹除命中的任意生物（绕开伤害/护甲/无敌判定，使用实体移除）。
- 右键：抹除 32 格内除玩家外的所有生物。
- 被动：携带在背包中时，每 5 tick 清除 64 格内名为 Super Steve / 超级史蒂夫 / Pig2 的生物，并免疫所有伤害。
- 不可损坏、防火、自带附魔光效；已加入战斗创造模式物品栏。

## 使用

1. 进入游戏后：`/give @s worldbreaker:final_edge`
2. 或者创造模式 → 战斗标签页找到「终焉裁决」。

## 构建

### GitHub Actions（推荐）

把本文件夹的内容上传为 GitHub 仓库根目录，push 后在仓库的 **Actions** 页面会自动运行 `Build` 工作流；构建完成后在该次运行的 **Artifacts** 区域下载 `worldbreaker-mod.zip`，解压得到 `worldbreaker-1.0.0.jar`。

仓库也可以直接点 **Actions → Build → Run workflow** 手动触发。

### 本地（需要 JDK 17 + Gradle 8.8）

```bash
gradle build
```

产物在 `build/libs/worldbreaker-1.0.0.jar`，放入 `mods/` 目录即可（客户端与服务端均需安装）。

## 说明

- 秒杀逻辑：先尝试以 `genericKill` 造成 `Float.MAX_VALUE` 伤害（保留正常掉落与死亡事件），若目标仍然存活或未被移除，则将其生命值置零并 `remove(KILLED)`，从而绕过 Super Steve 的防御移除与 Pig2 的抗性逻辑。
- 目标识别：按实体注册 ID 含 `pig2` / `supersteve` / `super_steve`，或显示名称含 `Pig2` / `Super Steve` / `超级史蒂夫` 来匹配。
