# 校园失物招领平台

## 小组成员与分工

| 姓名 | 学号 | 负责模块 | 主要职责 |
| --- | --- | --- | --- |
| 陆泓（组长） | 241250105 | 总体设计、智能匹配与寻物助手 | 设计前后端接口，负责候选筛选、AI 比对、助手工具调用和系统联调 |
| 刘君杰 | 241250049 | 师生端与前端交互 | 负责寻物与招领大厅、图文发布、物品详情、认领申请和消息中心 |
| 刘洋 | 241250037 | 招领处工作台与认领业务 | 负责物品入库、保管台账、证件登记、认领审核及相关数据表 |
| 李新昊 | 241250002 | 管理后台、统计与测试 | 负责用户和公告管理、争议处理、统计看板、测试验证与运行文档 |

### 成员负责的文件边界

下表按代码维护职责分配。前端路径相对于 [前端 src 目录](campus-lostfound-frontend/src/)，后端 Java 路径相对于 [后端 project 包](campus-lostfound-backend/src/main/java/com/lostfound/project/)。表中列出的后端服务接口也包含 `service/impl/` 下的同名实现类，例如 `ClaimService.java` 对应 `ClaimServiceImpl.java`。

| 成员 | 前端文件范围 | 后端文件范围 |
| --- | --- | --- |
| 陆泓 | 寻物助手和匹配页面 `views/user/Assistant.vue`、`views/user/MyMatch.vue`；对应组件 `components/assistant/`、`components/chat/`、`components/match/`；流式交互 `composables/useAssistantStream.js`。 | 助手工具与向量检索归 `agent/`；助手和匹配接口归 `controller/AgentRunController.java`、`controller/AssistantController.java`、`controller/MatchController.java`；服务归 `service/Assistant*Service.java`、`service/Match*Service.java`。 |
| 刘君杰 | `views/user/` 中除上述两页外的师生页面，以及 `components/hall/`、`components/publish/`、`components/item/`、`components/message/`。认领申请表单归 `components/claim/ClaimApplyDialog.vue`，师生认领中心归 `views/user/ClaimCenter.vue`。 | 寻物、招领和消息接口归 `controller/LostItemController.java`、`controller/FoundItemController.java`、`controller/NotificationController.java`；对应服务归 `service/LostItemService.java`、`service/FoundItemService.java`、`service/NotificationService.java`，实时通知归 `websocket/`。 |
| 刘洋 | 招领处页面 `views/staff/`、入库表单 `components/depot/`、工作人员看板 `components/staff/`。认领审核和证件核验组件归 `components/claim/ClaimReviewPanel.vue`、`components/claim/CredentialMarkDialog.vue`；认领和台账请求归 `api/claim.js`、`api/depot.js`。 | 认领与台账接口归 `controller/ClaimController.java`、`controller/DepotController.java`；认领状态流转、辅助核验及出入库逻辑归 `service/ClaimService.java`、`service/ClaimAiService.java`、`service/DepotService.java`。 |
| 李新昊 | 管理页面 `views/admin/`、审核与仲裁组件 `components/admin/`、统计图表 `components/charts/`，以及管理和统计请求 `api/admin.js`、`api/stats.js`。 | 管理接口归 `controller/Admin*Controller.java`；统计和信息审核服务归 `service/StatsService.java`、`service/AuditService.java`。另负责[后端测试目录](campus-lostfound-backend/src/test/)和项目根目录的 `README.md`。 |

**共用文件按以下范围维护。**

- [前端路由](campus-lostfound-frontend/src/router/index.js)由刘君杰维护登录、师生通用路由和路由守卫，陆泓维护助手与匹配页面的路由，刘洋维护招领处路由，李新昊维护管理端路由。
- [数据库初始化脚本](campus-lostfound-backend/database/init.sql)按表分工，建表语句和对应演示数据归同一人。陆泓负责匹配、对话、识别与向量表（`match_record`、`ai_*`、`agent_*`）；刘君杰负责物品、附件、个人资料及消息（`lost_item`、`found_item`、`sys_file_info`、`user_profile`、`notification`）；刘洋负责认领和实物台账（`claim`、`depot_item`）；李新昊负责账号、分类地点、内容和配置（`sys_user`、`category`、`location`、`notice`、`guide`、`thanks`、`sys_config`）。

## 选题背景

### 用户故事

周三傍晚，小林离开图书馆才发现耳机不见了。她在班级群里问了两遍，第二天才知道，有位同学在另一个群发过拾获照片，并把耳机交给了招领处。小林在平台上补发寻物启事，写下离馆时间、楼层和耳机颜色。工作人员登记的是“二楼窗边的头戴式耳机”，两人的用词不同，时间和地点却对得上。收到匹配通知后，小林在认领申请里写下左侧耳罩内有一道蓝色笔痕。工作人员翻开耳罩核实标记，约她到服务台领取，并在交还耳机后更新了台账。

### 从故事到需求

群聊按人群分隔，失主往往不知道该去哪里找消息。因此，平台把寻物启事和拾获登记放进可检索的大厅，用统一的分类、时间和地点关联两侧记录。物品描述相似时，系统把线索发给相关师生，由认领人补充只有持有人容易说清的细节。对于招领处代管的物品，工作人员还需要知道实物放在哪、申请由谁审核、何时交还，因此平台将线上认领与线下保管台账关联。

## 系统设计

### 技术栈

| 层次 | 技术 | 在项目中的用途 |
| --- | --- | --- |
| 浏览器界面 | Vue 3、Vue Router 4、Pinia、Element Plus、ECharts | 组织师生、招领处和管理员页面，维护登录状态，展示表单、台账和统计图表。 |
| 构建与通信 | Vite 7、Axios、WebSocket、SSE | Vite 构建前端并在开发时代理 `/api`。Axios 发起业务请求，WebSocket 推送通知，SSE 持续返回助手进度和回答。 |
| 后端服务 | Java 21、Spring Boot 3.4.4、Spring Security、JWT | 提供 REST 接口，校验登录身份，并按角色及业务权限处理发布、审核和管理操作。 |
| 数据与文件 | MySQL 8、MyBatis-Plus、本地上传目录 | 数据库存放物品、认领、台账、通知及向量索引。上传文件保存在磁盘，文件信息登记在数据库中。 |
| 智能服务 | Spring AI、OpenAI 兼容模型接口、BGE 中文嵌入模型 | 对话模型参与助手问答和候选比对，嵌入模型支持按语义查找线索，视觉模型从上传照片中提取物品特征。 |

前后端的依赖与版本分别见 [package.json](campus-lostfound-frontend/package.json) 和 [pom.xml](campus-lostfound-backend/pom.xml)。

### 系统数据流图

下图以招领处代管物品为例。箭头标注服务之间传递的数据，圆柱表示 MySQL 中的相关数据表。

```mermaid
flowchart TD
    User["师生端"] -->|寻物启事或拾获信息| Publish["发布与信息审核"]
    Staff["招领处工作台"] -->|实物特征与库位| Depot["入库登记"]
    Depot -->|保管记录| Ledger[("实物台账 depot_item")]
    Depot -->|关联招领信息| Publish
    Publish -->|物品信息与审核状态| Items[("lost_item / found_item")]
    Publish -->|审核通过的物品 ID| Match["候选筛选与匹配评分"]
    Items -->|对侧物品的分类、时间、地点、特征| Match
    Match -->|候选物品对| AI["对话模型"]
    AI -->|分数、依据与疑点| Match
    Match -->|比对结果| Matches[("匹配记录 match_record")]
    Match -->|达到阈值的线索| Notify["通知服务"]
    Notify -->|消息记录| Inbox[("notification")]
    Notify -->|WebSocket 匹配提醒| User
    User -->|认领申请与辨识特征| Claim["认领与审核"]
    Staff -->|核验结果与审核理由| Claim
    Claim -->|申请与审核状态| Claims[("认领记录 claim")]
    Staff -->|线下交还后的领出登记| Ledger
```

师生也可以主动向寻物助手描述物品。助手调用关键词查询或向量检索取得候选，再按物品 ID 查询详情，将时间差异、相似特征和物品链接通过 SSE 返回给提问者。

### 业务规则

| 环节 | 实现方式 |
| --- | --- |
| 发布与查询 | 师生在 Vue 3 页面填写分类、时间、地点和特征，可上传照片并调用视觉模型辅助描述。后端分别将寻物启事与招领信息存入 MySQL 的 `lost_item` 和 `found_item`。 |
| 双向匹配 | 从一条寻物或招领记录出发，按分类、校区和时间初筛另一侧记录。拾获时间窗口为丢失前 1 天至后 14 天。按地点和时间接近程度取最多 8 条，交给模型从分类、时间、地点和特征四个维度比对。 |
| 通知与认领 | 匹配分数、依据和疑点存入 `match_record`。总分达到配置阈值（初始值 75 分）时，系统通知双方。普通物品由拾获者审核认领申请，招领处代管物品和证件卡类由工作人员审核。 |
| 对话寻物 | 寻物助手可组合关键词查询、向量检索和详情查询，通过 SSE 向页面推送进度与回答。师生可查看候选物品，进一步核对拾获日期和识别特征。 |

## 环境依赖与本地运行

| 组件 | 版本或要求 |
| --- | --- |
| Java / Maven | 项目编译目标为 Java 21，建议使用 JDK 21 和 Maven 3.9.x |
| MySQL | 8.0，初始化脚本使用 `utf8mb4`，默认连接 `127.0.0.1:3306/lostfound` |
| Node.js / npm | Node.js 20.19 及以上的 20.x，或 22.12 及以上版本，使用 npm 安装锁文件中的依赖 |
| AI 服务 | 对话、嵌入和视觉功能需要可用的模型服务及密钥。项目默认使用硅基流动，博查联网搜索为可选功能 |

以下命令以 Windows PowerShell 为例，每个终端均从项目根目录开始。

### 1. 初始化演示数据库

**初始化脚本会先删除整个 `lostfound` 数据库，再重建表并导入演示数据。** 请使用空的本地演示实例，或先备份需要保留的同名库。已有可用数据库时可直接进入下一步。

```powershell
Set-Location campus-lostfound-backend
mysql --host=127.0.0.1 --port=3306 --user=root --password --default-character-set=utf8mb4 --execute="source database/init.sql"
```

### 2. 启动后端

在新的终端运行以下命令。首次克隆后，设置数据库密码、用于签发登录令牌的随机长密钥和模型服务密钥。重复启动时使用相同的 JWT 密钥。已有本地配置的开发者可将这些值保存在后端根目录的 `application-local-secrets.yml` 中，该文件由 Git 忽略。数据库地址、上传目录及模型名称见 [application.yml](campus-lostfound-backend/src/main/resources/application.yml)。

```powershell
Set-Location campus-lostfound-backend
$env:SPRING_DATASOURCE_USERNAME = 'root'
$env:SPRING_DATASOURCE_PASSWORD = Read-Host '请输入本地 MySQL 密码' -MaskInput
$env:PROJECT_JWT_SECRET = Read-Host '请输入本项目的随机 JWT 密钥' -MaskInput
$env:SPRING_AI_OPENAI_API_KEY = Read-Host '请输入模型服务密钥' -MaskInput
mvn spring-boot:run
```

后端默认地址为 `http://localhost:8080/api`。上述 `-MaskInput` 参数适用于 PowerShell 7.1 及以上版本。

### 3. 启动前端并体验认领流程

```powershell
Set-Location campus-lostfound-frontend
npm.cmd ci
npm.cmd run dev
```

打开 [本地平台](http://localhost:5173)。登录页提供演示账号 `user`（师生）、`staff`（招领处）和 `admin`（管理员），演示密码均为 `123456`。体验认领时，可先用师生账号在招领大厅选择一件物品，填写能够证明归属的特征并提交申请，再用招领处账号进入认领审核页核对申请，最后切回师生账号查看处理结果。

## 持续集成与合并流程

从最新的 `main` 创建工作分支，完成修改后提交 Pull Request（PR）。每个目标为 `main` 的 PR 都会并行运行两项检查，合并到 `main` 后还会再次运行。[查看流水线配置](.github/workflows/ci.yml)

| 必需检查 | 执行内容 |
| --- | --- |
| `Backend verify` | 使用 JDK 21 执行 `mvn verify`，编译后端、运行测试并打包 Spring Boot 应用。 |
| `Frontend build` | 使用 Node.js 24 和 `npm ci` 安装锁定版本的依赖，再执行 `npm run build` 生成生产构建。 |

合并前，工作分支须与最新的 `main` 同步，两项检查均须通过。管理员也通过 PR 合并。检查失败时，可在 PR 的 **Checks** 页查看对应任务的日志，修复后推送到原工作分支即可重新运行。

## 实验结果

| 验证项目 | 环境与方法 | 结果 |
| --- | --- | --- |
| 后端上传目录测试 | Windows 11、JDK 23.0.2、Maven 3.9.14，运行 `mvn test` | 3 项通过，失败、错误、跳过均为 0。覆盖从项目根目录启动、从后端目录启动、显式指定上传路径三个场景。 |
| 前端生产构建 | Node.js 24.11.1、npm 11.6.2，使用 Vite 构建至独立输出目录 | 成功转换 2,531 个模块，单次构建耗时 13.47 秒。 |
| 寻物助手检索案例 | 项目保存的一次运行记录。输入为“昨天在图书馆丢了黑色无线耳机”，要求仅检索线索 | 完成 4/4 个计划步骤，耗时 28.139 秒。助手找到图书馆的黑色头戴式耳机，但指出拾获日期与报失日期不符，将其列为待核实线索。记录中的数据库写入涉及会话、消息和向量索引，寻物与招领物品表均无写入。 |

前两项可在对应模块目录分别运行 `mvn test` 和 `npm.cmd run build` 复核。前端默认输出到 `dist/`。助手案例引用本地观察记录的 `metrics`、`finalContent` 和 `sqlChanges` 字段。表中耗时对应这一次查询，公开仓库仅收录汇总结果。
