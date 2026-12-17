# 基于后续新版原版升级平板 HD 版操作规范 (Upgrade Guide)

> 当上游原版（如 `v0.1.16+`）发布新版本后，**所有更新都必须以本仓库当前最新的平板 HD 代码为基础进行迁移编译**，禁止退回未包含平板扩展层或 Batch 1/2 功能的旧快照。

## 升级流水线步骤

1. **解包新版原版 APK 到独立目录**（切勿覆盖旧的基准备份）：
   ```powershell
   java -jar C:\Users\Administrator\.gemini\antigravity\scratch\apktool.jar d -f <新版原版.apk> -o C:\Users\Administrator\.gemini\antigravity\scratch\apk_unpacked_v16
   ```
2. **以本仓库最新源码注入新版原版基线**：
   ```powershell
   python -u apply_v15_tablet_hd.py --mode overwrite --base-dir C:\Users\Administrator\.gemini\antigravity\scratch\apk_unpacked_v16 --version-name 1.1 --version-code 1100
   ```
3. **检查与适配上游变更点**：
   - 若某条 `replace_once(...)` 断言因上游行号或 `.locals` / 寄存器编号微调未命中，只需按报错的 `label` 在新版对应 `.smali` 文件查看新行文，更新 `apply_v15_tablet_hd.py` 中的匹配片段与寄存器映射，保留 `src/com/godot/game/*.java` 主逻辑不动。
   - 若上游新增/修改了 `ExtraSettingsRepository`、`SteamWorkshopActivity`、`ModsPage` 或 `InGameOverlayController` 签名，同步更新 `stubs/` 与对应的 Java 模块。
4. **回归验证与发布**：
   - 运行 `python tests/run_parser_test.py` 确认离线解析与算法单测全部通过；
   - 使用 `dexdump.exe -d` 核对新生成 APK 中 `classes11.dex` 的所有 Hook 点；
   - 提交代码变更至本仓库并发布新版本 GitHub Release 附件。
