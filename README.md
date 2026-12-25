# exercise-demo：Spring Cloud Alibaba 微服务练手项目

一个最小但完整的下单流程，用来练手 **Nacos + MySQL + Redis + RocketMQ + Seata** 这套微服务底座如何协作。业务故意做得很小（查商品、下单、扣库存、扣余额、发通知），目的是让你把注意力放在组件之间的配合上，而不是业务代码。

核心演示场景：

- 用户 1（余额 1000 元）买 100 元的商品 → 下单成功，库存和余额一起扣减，并异步收到一条通知。
- 用户 2（余额只有 10 元）买同一件商品 → 扣余额失败，**已经建好的订单和已经扣掉的库存被自动回滚**。这就是 Seata 分布式事务。

## 版本组合

版本不匹配是这套架构最常见的坑，本项目锁死一组已验证的组合，不要随意升级单个组件：

| 组件 | 版本 |
|---|---|
| JDK | 17 |
| Spring Boot | 3.2.4 |
| Spring Cloud | 2023.0.1 |
| Spring Cloud Alibaba | 2023.0.1.0 |
| Nacos | 2.3.2 |
| Seata | 2.0.0 |
| RocketMQ | 5.1.4 |
| MySQL | 8.0 |
| Redis | 7 |

## 每个组件在本项目里具体干什么

不是泛泛介绍，下面每条都对应本项目里的真实行为：

- **Nacos（8848）**：5 个业务服务启动后把自己的地址注册到 Nacos；订单服务调用库存、账户服务时不写死 IP，而是去 Nacos 查。配置也放 Nacos，可以改完不重启就生效（见验证步骤 d）。Nacos 自己的配置数据持久化在 MySQL 的 `nacos` 库里。
- **MySQL（3306）**：正式账本。商品、库存、账户余额、订单都存在这里，每个业务服务一个库。Nacos 和 Seata 的系统数据也各有一个库。参与 Seata 事务的业务库里有一张 `undo_log` 表，存回滚所需的信息。
- **Redis（6379）**：两处用途。一是商品查询的缓存（cache-aside）：查商品先查 Redis，没有再查 MySQL 并回填，第二次查同一商品直接走缓存。二是通知服务把消费到的通知消息存进 Redis，供 `GET /api/notifications` 查询。
- **RocketMQ（NameServer 9876 + Broker 10911）**：订单事务提交成功后，订单服务往 `order-created-topic` 发一条消息，通知服务异步消费。通知慢或暂时挂掉都不影响下单结果，消息会留在 Broker 里等消费。NameServer 只做路由目录，真正存消息的是 Broker。
- **Seata（8091，控制台 7091）**：下单时订单服务开启全局事务，建订单、扣库存、扣余额是三个分支。任何一步失败（比如用户 2 余额不足），Seata 协调已完成的分支全部回滚，保证三处数据要么一起成功、要么像没发生过。

业务服务：

| 服务 | 端口 | 职责 |
|---|---|---|
| gateway-service | 8080 | 统一入口，所有请求先进网关再转发 |
| order-service | 8081 | 下单（Seata 全局事务）、查订单、事务提交后发 MQ 消息 |
| inventory-service | 8082 | 查商品（Redis cache-aside）、扣库存 |
| account-service | 8083 | 查余额、扣余额 |
| notification-service | 8084 | 消费 MQ 消息存 Redis、查通知列表 |

## 架构图

```mermaid
flowchart LR
    Client["curl / 浏览器"] --> GW["gateway-service<br/>8080"]
    GW --> Order["order-service<br/>8081"]
    GW --> Inv["inventory-service<br/>8082"]
    GW --> Acc["account-service<br/>8083"]
    GW --> Noti["notification-service<br/>8084"]

    Order -- "扣库存" --> Inv
    Order -- "扣余额" --> Acc
    Order -- "事务提交后发消息<br/>order-created-topic" --> Broker["RocketMQ Broker<br/>10911"]
    Broker --> Noti

    Inv -- "先查缓存" --> Redis[("Redis<br/>6379")]
    Noti -- "存通知" --> Redis
    Order --> MySQL[("MySQL<br/>3306")]
    Inv --> MySQL
    Acc --> MySQL

    GW -. "注册/发现/配置" .-> Nacos["Nacos<br/>8848"]
    Order -.-> Nacos
    Inv -.-> Nacos
    Acc -.-> Nacos
    Noti -.-> Nacos
    Order -. "全局事务协调" .-> Seata["Seata Server<br/>8091"]
    Inv -.-> Seata
    Acc -.-> Seata

    NS["RocketMQ NameServer<br/>9876"] -. "路由目录" .-> Broker
```

下单时序（用户 1 成功路径）：

1. 请求经网关到订单服务，订单服务开启 Seata 全局事务。
2. 订单服务在订单库建订单（分支 1），调用库存服务扣库存（分支 2），调用账户服务扣余额（分支 3）。
3. 三个分支都成功 → 全局事务提交，订单状态 `PAID`。
4. 事务提交后，订单服务发 RocketMQ 消息，通知服务消费并把通知存入 Redis。

用户 2 失败路径：第 3 步扣余额时发现余额不足抛异常 → Seata 回滚分支 1、2 → 订单不存在、库存恢复原样，接口返回失败。

## 快速开始

### 前置条件

- Docker（Engine 或 Docker Desktop）+ Docker Compose v2（`docker compose version` 能输出版本号）。
- 内存：建议给 Docker 至少 **8 GB**。6 个中间件容器 + 5 个 Java 服务同时跑，4 GB 很容易 OOM 或启动超时。
- 磁盘：首次构建要拉镜像和 Maven 依赖，预留 10 GB 以上。
- 本机端口 8080–8084、3306、6379、8848、9848、9876、10911、7091、8091 未被占用（所有端口只绑定 `127.0.0.1`，不会暴露到局域网/公网）。

### 启动

```bash
git clone https://github.com/huc-a/exercise_demo.git
cd exercise_demo

# 可选：复制环境变量文件，按需改密码等
cp .env.example .env

# 构建并启动全部容器（中间件 + 5 个业务服务）
docker compose up -d --build
```

首次启动要下载镜像、编译 5 个服务、初始化数据库，**几分钟是正常的**。后续启动会快很多。

### 等服务就绪

```bash
# 看容器状态，全部 Up（healthy）才算好
docker compose ps

# 跟踪日志，看到各服务 Started / 注册成功
docker compose logs -f order-service

# 网关通了再开始验证（返回商品 JSON 即就绪）
curl http://127.0.0.1:8080/api/products/1
```

如果 curl 一时连不上，等 30 秒再试；Java 服务要等 Nacos、MySQL、Seata 都就绪后才完成注册。

### 控制台地址

| 控制台 | 地址 | 账号 |
|---|---|---|
| Nacos | http://127.0.0.1:8848/nacos | `nacos` / `nacos` |
| Seata | http://127.0.0.1:7091 | `seata` / `seata` |

在 Nacos 控制台「服务管理 → 服务列表」里应该能看到 5 个业务服务都已注册上线——这是判断整套环境是否真的通了的第一检查点。

### 种子数据

| 数据 | 内容 |
|---|---|
| 商品 1 | 练习商品A，100 元，库存 100 |
| 商品 2 | 练习商品B，50 元，库存 5 |
| 用户 1 | 余额 1000 元 |
| 用户 2 | 余额 10 元（专门演示余额不足回滚） |

## 动手验证四步

下面命令都走网关 `http://127.0.0.1:8080`，可直接粘贴。也可以一键跑脚本：`bash scripts/smoke-test.sh`。

### a) 查商品两次，第二次走 Redis 缓存

```bash
curl http://127.0.0.1:8080/api/products/1
curl http://127.0.0.1:8080/api/products/1
```

预期：两次都返回商品 1（练习商品A，价格 100，库存 100，字段名以实际返回为准）。第一次查时 Redis 里没有，库存服务查 MySQL 并回填缓存；第二次直接命中 Redis。

验证缓存里确实有 key（key 名以实际为准，先用通配符找）：

```bash
docker compose exec redis redis-cli --scan --pattern '*product*'
# 如果 Redis 设了密码，加上 -a <密码>（见 .env）
docker compose exec redis redis-cli --scan --pattern '*product*' | head -1 | xargs -I{} docker compose exec redis redis-cli GET {}
```

能看到商品 JSON，说明 cache-aside 生效。把这个 key 删掉（`DEL <key>`）再查一次商品，key 会重新出现——这就是缓存回填。

### b) 用户 1 下单成功

```bash
# 下单：用户1 买 商品1 x1（100 元）
curl -X POST http://127.0.0.1:8080/api/orders \
  -H 'Content-Type: application/json' \
  -d '{"userId":1,"productId":1,"count":1}'
```

预期：返回订单信息，状态为 `PAID`，记下返回的订单 `id`。然后逐项核对：

```bash
# 查订单（把 1 换成上一步返回的 id）
curl http://127.0.0.1:8080/api/orders/1

# 库存应从 100 变成 99
curl http://127.0.0.1:8080/api/products/1

# 用户1 余额应从 1000 变成 900
curl http://127.0.0.1:8080/api/accounts/1

# 通知列表应出现这笔订单的通知（异步的，可能要等 1-2 秒再查）
curl http://127.0.0.1:8080/api/notifications
```

四项都对，说明 Seata 事务提交 + RocketMQ 异步通知整条链路通了。

### c) 用户 2 下单失败，观察 Seata 回滚

先记下当前库存（上一步后应为 99），然后用余额只有 10 元的用户 2 买 100 元的商品 1：

```bash
curl http://127.0.0.1:8080/api/products/1

curl -X POST http://127.0.0.1:8080/api/orders \
  -H 'Content-Type: application/json' \
  -d '{"userId":2,"productId":1,"count":1}'
```

预期：接口返回失败（余额不足之类的错误）。关键是验证**没有留下半成品数据**：

```bash
# 库存应和下单前一模一样（没被扣掉）
curl http://127.0.0.1:8080/api/products/1

# 用户2 余额仍是 10
curl http://127.0.0.1:8080/api/accounts/2

# 通知列表不应多出用户2 的成功通知
curl http://127.0.0.1:8080/api/notifications
```

下单流程里订单其实已经建了、库存也扣了，是扣余额失败后 Seata 把前两步回滚掉的。可以去 Seata 控制台（http://127.0.0.1:7091）看这笔全局事务的回滚记录。

### d) 在 Nacos 改配置，服务动态刷新

仓库 `nacos-config/` 目录里有示例配置文件。做法：

1. 先看当前值（还没建 Nacos 配置时是本地默认值）：

   ```bash
   curl http://127.0.0.1:8080/api/orders/config-demo
   # {"featureEnabled":false,"greeting":"hello from local application.yml"}
   ```

2. 打开 Nacos 控制台 →「配置管理 → 配置列表」→ 点「+」新建。
3. **Data ID** 填 `order-service.yaml`；**Group** 填 `DEFAULT_GROUP`；配置格式选 YAML。
4. 把 `nacos-config/order-service.yaml` 的内容粘贴进去，发布。
5. 不重启服务，再查一次，上面的值应变成示例里的 `true` 和 `hello from nacos config`。然后把 `demo.greeting` 改成任意一句话再发布，接口会跟着变。

这演示的是配置中心的核心价值：改配置不用重新打包、不用重启服务，Nacos 会把变更推送给订阅的服务。注意 Data ID 和 Group 必须与服务配置里声明的一致，写错一个字服务就读不到，也不会报错——这是最常见的「改了没生效」原因。

## 目录结构

```text
exercise-demo/
├── docker-compose.yml      # 全部容器编排（中间件 + 5 个业务服务）
├── .env.example            # 环境变量示例（密码等），复制为 .env 使用
├── gateway-service/        # 网关 8080
├── order-service/          # 订单服务 8081
├── inventory-service/      # 库存服务 8082
├── account-service/        # 账户服务 8083
├── notification-service/   # 通知服务 8084
├── sql/                    # 建库建表 + 种子数据 SQL
├── config/                 # 中间件配置（Seata、RocketMQ broker.conf 等）
├── nacos-config/           # Nacos 配置示例（验证步骤 d 用）
└── scripts/
    ├── smoke-test.sh       # 一键冒烟测试
    └── reset-demo.sh       # 重置演示数据（删卷重建，有确认）
```

## 常见问题排查

**发消息超时 / 下单卡住最后报错，但能连上 NameServer**
多半是 RocketMQ 的 `brokerIP1` 填错。Broker 会把 `brokerIP1` 告诉客户端，客户端按这个地址直连 Broker。本项目业务服务和 Broker 在同一 Docker 网络，`brokerIP1` 应填 Broker 的容器名（见 `config/` 下的 `broker.conf`）；如果你把业务服务改到宿主机上跑，就要填宿主机 IP 并放通 10911。

**服务注册不上 Nacos / Nacos 服务列表是空的**
Nacos 2.x 客户端走 gRPC，需要 **9848** 端口（8848 + 1000），只通 8848 不够。检查 `docker compose ps` 里 Nacos 的端口映射和容器状态，再看业务服务日志里连接 Nacos 的报错。另外确认服务配置里的 Nacos 地址在容器内用的是服务名（如 `nacos:8848`）而不是 `localhost`。

**Seata 找不到 TC / 下单报事务相关错误**
检查三处一致性：Seata Server 注册到 Nacos 的 namespace、group，与业务服务配置里 `seata.registry.nacos` 的 namespace、group 必须完全一致；业务服务的事务组名（tx-service-group）与 Nacos 里 `seataServer.properties` 的 `service.vgroupMapping.<事务组>` 映射要对上。任何一处写错，客户端都找不到事务协调器。

**端口被占用，容器起不来**
报错里会写哪个端口。先 `docker compose ps` 看是不是旧容器没停，再查本机占用（如 `lsof -i :8080` 或 Windows 上 `netstat -ano | findstr 8080`），停掉占用进程或改 `docker-compose.yml` 里的宿主机端口。

**第一次构建很慢 / 中途下载失败**
首次要拉全部镜像 + Maven 依赖，网络慢时几分钟到十几分钟都正常。失败就重跑 `docker compose up -d --build`，已下载的层会复用。国内网络可给 Docker 和 Maven 配镜像加速。

**容器反复重启**
`docker compose logs <服务名>` 看第一条报错。常见原因：内存不够被 OOM kill（加大 Docker 内存）、依赖的中间件还没就绪（等一会或看 healthcheck 状态）、数据库初始化 SQL 没执行完。

## 安全提醒

这是练手项目，默认配置**只适合本机**：

- Nacos `nacos/nacos`、Seata `seata/seata`、MySQL/Redis 密码都是练习默认值；所有端口只绑定 `127.0.0.1`，本机之外访问不到。
- 如果要放到云服务器或公网，至少先做：改掉全部默认密码、用防火墙/安全组限制中间件端口来源（3306、6379、8848、9876、10911、7091、8091 绝不裸露公网）、网关前加 HTTPS、`.env` 不要提交到 Git。
- 不要把真实业务数据和真实支付/短信密钥放进这个练习环境。

## 练手练习题

由易到难，每题练一个点：

1. **加取消订单**：`POST /api/orders/{id}/cancel`，恢复库存、退回余额，练 Seata 事务的反向操作和幂等（重复取消不能重复退）。
2. **商品列表加缓存**：给商品列表接口也做 cache-aside，并处理单个商品变更时列表缓存失效，练缓存一致性。
3. **通知落库**：通知服务把消息存 MySQL 而不是 Redis，练 MQ 消费的幂等（同一消息重复投递只存一条）。
4. **订单超时取消**：下单先建 `UNPAID` 订单，发 RocketMQ 延迟消息，超时未支付自动取消并恢复库存，练延迟消息和状态机。
5. **加 Sentinel 限流**：给网关或下单接口加限流规则，压测看被限流时的返回，练流量治理。
6. **库存防超卖**：把商品 2 库存改小，并发下单抢购，观察超卖并用数据库乐观锁/条件更新修复，练并发一致性。
7. **服务扩容**：把 inventory-service 起两个实例注册到 Nacos，观察订单服务调用的负载均衡，练服务发现的实际价值。
8. **故障演练**：下单中途停掉通知服务，恢复后看通知是否补发；再停掉一个中间件，记录各接口的表现，练对单点故障的直观认识。

## 停止与清理

```bash
# 停止全部容器，保留数据（下次 up 数据还在）
docker compose down

# 停止并删除全部数据卷：MySQL 数据、Redis 数据、Nacos 配置、MQ 消息全没，
# 下次启动会重新初始化种子数据。只在想彻底重置时用。
docker compose down -v
```

想一键重置演示数据（带确认提示）：

```bash
bash scripts/reset-demo.sh
```

## 脚本

- `bash scripts/smoke-test.sh`：依次验证查商品、下单成功、通知到达、余额不足回滚、库存/余额复查，失败会指出哪一步并以非 0 退出码结束。可通过 `BASE_URL` 环境变量改网关地址。
- `bash scripts/reset-demo.sh`：删除全部数据卷并重新构建启动，恢复到种子数据状态，执行前需输入 `yes` 确认。
