# Modrinth 八文件自动发布

Modrinth 与 CurseForge 共用 `.github/workflows/publish-curseforge.yml` 的一次八文件构建，避免分别构建出不同的包。Modrinth 元数据由 `scripts/modrinth-release.py` 从已校验的 CF 清单转换，并再次检查精确文件路径、哈希、加载器描述、许可、署名和打包译文。

2026-11-13 起，后续发布增加 26.3 Fabric／NeoForge，共四线八包。以下首次六包发布的历史事实仍保留；专用 0.2.2 补发工作流固定检出 `59485e1a8ae2fd90cf884823d84514881d301604` 的六包工具，避免补发时误加入新版本线。

## 一次性设置

1. 在 https://modrinth.com/settings/pats 创建发布 Token，只授权 `PROJECT_READ`、`VERSION_READ`、`VERSION_CREATE`。日常发布不需要删除、财务、账号管理或项目修改权限。Token 到期后只需轮换 Secret。
2. 在 https://github.com/YurisCat/Echo-Warrior/settings/secrets/actions 保存仓库 Secret `MODRINTH_API_TOKEN`。直接在 GitHub 填入值，不写入代码、本地文件、聊天或 Actions 输出。
3. 首次通过 Modrinth 页面创建 `Echo Warrior` 项目草稿，slug 使用 `echo-warrior`，类型为 Mod。使用现有人工制作图标、宣传素材和真实游戏截图，保留署名。页面内容参考 `docs/MODRINTH_DESCRIPTION.md`，设源码链接为 `https://github.com/YurisCat/Echo-Warrior`，许可证为 Custom，说明代码与素材的混合许可。
4. 首次版本上传后，在平台 Disclosures 设置启用 **Contains AI-generated content**，具体披露辅助开发、翻译和部分页面准备；玩法与设计、美术、模型、动画、GUI、物品图标和宣传美术按实际人工贡献署名。空项目暂不开放此设置；不能仅靠正文一句说明替代平台披露字段。
5. 获得项目稳定的八位 ID 后，在仓库 Actions **Variables** 保存 `MODRINTH_PROJECT_ID`。它不是密钥；不要填 slug 或网址。该变量启用未来 `v*` 标签的 Modrinth 自动上传。
6. 上传六个首次版本、登记运行环境并完成页面、分类及披露后，再通过页面提交项目审核。日常版本上传 Token 无需扩大到 `PROJECT_WRITE`；首次审核与页面修改由作者本人或获得作者明确授权的代理通过原生界面执行。API 接受版本、项目处于审核中、公开可见分别记录，不能混为同一个结果。

2026-10-05，作者明确授权创建项目、复用现有人工作品及 AI 披露、通过 Actions 补发六个 0.2.2 正式包并提交审核。项目 ID `La3rOItG` 已登记到仓库 Variable；[Echo Warrior](https://modrinth.com/mod/echo-warrior) 六包上传并验证成功，当前处于 **processing / Under review**，尚不能宣称审核通过。完整记录见 [0.2.2 Modrinth 首发](releases/0.2.2-modrinth.md)。

2026-10-05，[GitHub Actions 只读验证](https://github.com/YurisCat/Echo-Warrior/actions/runs/37215490592)通过：保存的 Token 具有真实私有项目读取能力；11 项 CF 与 22 项 Modrinth 离线检查、本地化门禁均通过。此轮没有上传文件，VERSION_CREATE 权限仍留待首次正式发布实证。

## 触发方式

- 推送新的 `v<mod_version>` 标签：上传 CF；配置 `MODRINTH_PROJECT_ID` 后，同一工作流也上传 Modrinth。
- 手动运行：默认不上传。`publish` 控制 CF，`publish_modrinth` 控制 Modrinth，两者可独立选择。
- 常规手动发布可以选择 `publish=false`、`publish_modrinth=true`。已发布的 `0.2.2` 补发与恢复必须使用下述原包工作流；不重推 `v0.2.2`，不重复发布已有 CF 文件，也不重新构建同版本后尝试复用已有 MR 版本。
- 2026-10-05 首发改用专用 `Publish original 0.2.2 to Modrinth` 工作流，下载 CF 正式发布运行 `35513312300` 的原六包 Artifact；`restore-published-0.2.2.py` 固定校验运行身份、源码提交及 `docs/releases/0.2.2.md` 的六个正式 SHA-256，再重新审计包内容与本地化。不重新构建已经发布的版本，不使用哈希不同的本地候选。
- `manual_release` 只控制 CF 待公开标记，不控制 Modrinth；Modrinth 的版本使用 `listed`，项目草稿/审核状态仍由平台管理。
- `allow_pending_localization` 仅在作者明确豁免当次发布的缺失或过期译文后开启，不能复用历史豁免。硬错误始终阻止上传。

## 无上传验证

`Check Modrinth configuration` 工作流运行离线守卫、本地化门禁，再用 Secret 执行只读 API 检查。变更该工作流或 Modrinth 脚本的直接 push 会触发检查，也支持手动执行。

Token 检查比较携带 Token 与匿名请求可见的 YurisCat 项目 ID；至少出现一个匿名不可见的项目才证明 Token 与 `PROJECT_READ` 有效。单独 HTTP 200 不能证明鉴权成功，因为 Modrinth 的公开读取接口可能把无效 Token 当作匿名请求。检查不会输出私有项目详情。如果账号已经没有私有项目，改用正式项目的 preflight；创建版本权限只在实际授权上传时才能实证。

本地准备仍先运行既有 CF 准备器：

```powershell
python scripts/check-localization.py --release-gate
python scripts/test_curseforge_release.py
python scripts/test_modrinth_release.py
python scripts/prepare-curseforge-release.py --require-jars
python scripts/modrinth-release.py prepare
```

不填 ID 时可以生成八份本地预览元数据，不能上传。已有正式包可用于元数据验证，但不得从有未提交代码修改的工作区重建同名正式版本。正式 CI 沿用 CF 的 Java 25 / 21 / 17 工具链和提交约束。

## 上传与恢复

- 八个独立版本号形如 `0.2.2+mc1.20.1-forge`，JAR 内仍是 `0.2.2`；每个版本只有一个准确加载器与 Minecraft 版本的主文件。
- 从 0.5.0 起，每个版本登记 GeckoLib 为必需依赖，Fabric 另登记 Fabric API。已发布的 0.4.2 仍需要 SmartBrainLib。上传前查询 Modrinth，确认每个组合有对应依赖文件；不捆绑前置、不承诺任意新版依赖都兼容。
- 第一次 POST 前检查两平台需要的 Secret/变量，并完成 Modrinth 项目身份、源码网址、自定义许可、依赖可用性和已有版本检查。随后先 CF、再 Modrinth；任一步失败，整个发布任务失败。
- 已有相同版本号必须具有完全相同的版本元数据、必需依赖及主文件名、大小、SHA-512，才复用已有版本 ID。发现差异或同 JAR 使用其他版本号时停止，不覆盖、不删除、不重复创建。
- 每个 POST 只执行一次。发起请求前保存“不确定远端结果”的记录，收到版本 ID 后立即保存，再校验响应和读取远端版本。网络超时不代表没有上传成功。
- `build/modrinth/responses/` 在失败后也保存为 Actions Artifact。八个版本最后再次查询全部确认，才写 `complete.json` 和完整发布 Summary。审核状态独立说明。
- Modrinth 部分失败后的恢复应手动选择 **CF 不上传、MR 上传**，脚本只补缺失项；不要重新跑 CF POST。CF 的部分失败继续遵循 `docs/CURSEFORGE_RELEASE.md`。
- 两平台不提供共同原子事务；不能因一平台成功就声称两平台完成发布。初次配置不改变游戏行为、控制或平衡，因此无需修改回声档案馆。

### 首次空项目的 API 兼容性

Custom 是前端选择项，v2 实际 ID 由名称推导，并非固定 `LicenseRef-Custom`。本项目名称设为 `Echo Warrior Mixed`，实际 ID 为 `LicenseRef-Echo-Warrior-Mixed`，URL 指向仓库 `LICENSE`；预检同时严格检查 ID 与 URL。官方实现见 [license.vue](https://github.com/modrinth/code/blob/main/apps/frontend/src/pages/%5Btype%5D/%5Bproject%5D/settings/license.vue)。

2026-10-05 实测新草稿在第一次版本上传前的 v2 `project_type` 为 `project`；官方 `LegacyProject::get_project_type` 根据版本加载器推导类型，无版本时默认 `project`。预检只为无版本、无加载器、无游戏版本的 draft 放行该类型；身份、源码、许可与六个 Mod JAR 守卫仍有效。已有版本或公开状态的泛型项目一律拒绝，24 项离线 Modrinth 检查覆盖该边界。

此问题归类为发布平台 API 兼容问题，不改变 Minecraft 版本、加载器、资源格式或运行生命周期；记录在本发布文档，不加入 Minecraft 移植手册。独立原包恢复测试阻止错误运行、篡改文件和部分恢复。提交审核之前仍需人工复核页面、许可、素材、AI 披露及六版本状态。

v2 创建版本还须显式指定 `environment=client_and_server`；省略时会继承先前版本或默认 unknown，不能只根据 CF Client/Server 标签推断已在 Modrinth 登记。脚本写入并验证该字段，26 项离线检查包含本地错误环境阻止联网、拒绝复用远端错误环境的版本。首批已接收文件通过作者授权的原生版本编辑界面补齐环境，不重传 JAR；后续上传直接携带此声明。官方实现见 [v2/version_creation.rs](https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/v2/version_creation.rs)。

## 官方依据

- [Modrinth API 鉴权和 User-Agent](https://docs.modrinth.com/api/)
- [创建版本的 multipart 格式](https://docs.modrinth.com/api/operations/createversion)
- [Token 权限定义](https://github.com/modrinth/code/blob/main/apps/labrinth/src/models/v3/pats.rs)
- [AI 使用及披露要求](https://support.modrinth.com/en/articles/16551575-disclosure-and-usage-of-ai)
- [GitHub Actions Secret 设置](https://docs.github.com/en/actions/security-for-github-actions/security-guides/using-secrets-in-github-actions)
