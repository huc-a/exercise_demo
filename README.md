# 微服务商城 mall-demo

一个完整的微服务商城练手系统：商城前台 + 商城后台 + 4 个后端微服务，
复用 exercise-demo 已部署的中间件（Nacos / MySQL / Redis / RocketMQ / Seata）。

## 系统结构

```mermaid
flowchart TB
    WEB["mall-web 商城前台<br/>127.0.0.1:3000"]
    ADMIN["mall-admin 商城后台<br/>127.0.0.1:3001"]
    GW["gateway-service 网关<br/>8090"]
    USER["user-service<br/>8091<br/>注册/登录/JWT"]
    PRODUCT["product-service<br/>8092<br/>分类/商品/库存"]
    ORDER["order-service<br/>8093<br/>下单/支付/发货"]
    NACOS["Nacos<br/>注册/配置中心"]
    MYSQL[("MySQL<br/>mall_user_db<br/>mall_product_db<br/>mall_order_db")]
    REDIS[("Redis<br/>商品缓存")]
    SEATA["Seata<br/>分布式事务"]
    MQ["RocketMQ<br/>order-paid-topic"]

    WEB --> GW
    ADMIN --> GW
    GW --> USER
    GW --> PRODUCT
    GW --> ORDER
    ORDER -. "Feign 查价/扣库存/恢复库存" .-> PRODUCT
    USER --> MYSQL
    PRODUCT --> MYSQL
    PRODUCT --> REDIS
    ORDER --> MYSQL
    ORDER -. "支付成功发消息" .-> MQ
    USER -. 注册 .-> NACOS
    PRODUCT -. 注册 .-> NACOS
    ORDER -. 注册 .-> NACOS
    GW -. 发现 .-> NACOS
    ORDER -. 全局事务 .-> SEATA
    PRODUCT -. 分支事务 .-> SEATA
```

## 服务与端口

| 服务 | 端口 | 说明 |
| --- | --- | --- |
| mall-web | 3000 | 商城前台（浏览商品、购物车、下单、支付） |
| mall-admin | 3001 | 商城后台（商品/分类管理、订单发货、数据统计） |
| gateway-service | 8090 | API 网关，前后台统一入口 |
| user-service | 8091 | 注册、登录（签发 JWT）、用户信息 |
| product-service | 8092 | 分类、商品、库存（Redis 缓存） |
| order-service | 8093 | 下单、支付、取消、发货、统计 |

中间件不在本项目里，复用 exercise-demo 的：MySQL 3306、Redis 6379、
Nacos 8848、RocketMQ 9876/10911、Seata 8091/7091。所有端口只绑 127.0.0.1。

## 启动前提与步骤

1. **先启动 exercise-demo 的中间件**（商城通过外部 Docker 网络
   `exercise-demo_default` 加入同一网络，用容器名访问中间件）：

   ```bash
   cd ../exercise-demo
   docker compose up -d mysql redis nacos rocketmq-nameserver rocketmq-broker seata
   ```

   商城服务名带 mall- 前缀，与 exercise-demo 的业务服务同网络共存不撞名，
   exercise-demo 的业务服务不用停。

2. **配置密钥**（必填，没有默认值，缺了 compose 直接报错）：

   ```bash
   cd ../mall-demo
   cp .env.example .env
   # 编辑 .env 填入真实值；JWT_SECRET / INTERNAL_TOKEN 用 openssl rand -hex 32 生成
   # MYSQL/REDIS/NACOS 密码要与 exercise-demo 中间件的实际密码一致
   ```

3. **导入商城数据库**（幂等脚本，可重复执行；必须带 utf8mb4，否则中文乱码）：

   ```bash
   docker exec -i exercise-mysql mysql --default-character-set=utf8mb4 -uroot -p < sql/mall-init.sql
   ```

4. **启动商城**：

   ```bash
   docker compose up -d --build
   docker compose ps
   ```

5. 打开前台 http://127.0.0.1:3000 ，后台 http://127.0.0.1:3001 。
   在 InstaBox 上跑时，用端口发布功能把 3000/3001/8090 发布出去再访问。

## 账号

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| admin | admin123 | 管理员（进后台），**首次登录后必须改密** |

普通用户在前台自己注册。种子数据只建管理员，不建演示账号。

## 购物流程

1. 前台浏览商品（商品列表走 Redis 缓存），加入购物车。
2. 登录后提交订单：order-service 查商品最新价格算总价，
   在 **Seata 全局事务**里建订单 + 扣库存，任一步失败全部回滚
   （比如库存不足，订单不会留下半成品）。
3. 订单状态 `UNPAID`，点支付（模拟支付）变为 `PAID`，
   事务提交后发 RocketMQ 消息 `order-paid-topic`。
4. 未支付订单可取消，状态变 `CANCELLED` 并恢复库存（同样是全局事务）。
5. 管理员在后台看到订单，点发货，状态变 `SHIPPED`。

订单状态流转：`UNPAID -> PAID -> SHIPPED`，或 `UNPAID -> CANCELLED`。

## 接口清单

统一走网关 `http://127.0.0.1:8090`。需登录的接口带请求头
`Authorization: Bearer <JWT>`（登录接口返回）。错误格式统一 `{message: "..."}`。

### 用户（user-service）

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| POST | /api/auth/register | 注册 | 无 |
| POST | /api/auth/login | 登录，返回 JWT | 无 |
| GET | /api/users/me | 当前用户信息 | 登录 |

### 商品（product-service）

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| GET | /api/categories | 分类列表 | 无 |
| GET | /api/products | 商品列表（可按分类/关键词查） | 无 |
| GET | /api/products/{id} | 商品详情 | 无 |
| POST/PUT/DELETE | /api/admin/products/** | 商品增删改、上下架 | ADMIN |
| POST/PUT/DELETE | /api/admin/categories/** | 分类增删改 | ADMIN |

### 订单（order-service）

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| POST | /api/orders | 下单 `{items:[{productId,count}],receiverName,receiverPhone,receiverAddress}` | 登录 |
| GET | /api/orders | 我的订单列表 | 登录 |
| GET | /api/orders/{id} | 订单详情 | 本人/ADMIN |
| POST | /api/orders/{id}/pay | 支付（模拟） | 本人 |
| POST | /api/orders/{id}/cancel | 取消订单并恢复库存 | 本人 |
| GET | /api/admin/orders?status=&page=1&size=10 | 全部订单分页 | ADMIN |
| POST | /api/admin/orders/{id}/ship | 发货 | ADMIN |
| GET | /api/admin/stats | 统计 `{orderCount,paidOrderCount,totalAmount}` | ADMIN |

服务间内部接口（不走网关，带 `X-Internal-Token` 头）：
`POST /internal/products/batch`（批量查商品）、
`POST /internal/products/deduct`（扣库存）、
`POST /internal/products/restore`（恢复库存）。

## 技术栈

Java 17、Spring Boot 3.2.4、Spring Cloud 2023.0.1、
Spring Cloud Alibaba 2023.0.1.0（Nacos/Seata）、RocketMQ 5.1.4、
MySQL 8.0、Redis 7、JdbcTemplate 手写 SQL、JWT HS256 手写签发/校验、
Vue 前端 + Nginx。每个服务独立数据库（mall_user_db / mall_product_db / mall_order_db）。

## 生产部署

### 1. 配置 .env（强密钥）

```bash
cp .env.example .env
openssl rand -hex 32   # 生成 JWT_SECRET，再生成一个给 INTERNAL_TOKEN
```

- `JWT_SECRET`、`INTERNAL_TOKEN`、`MYSQL_ROOT_PASSWORD`、`REDIS_PASSWORD`、
  `NACOS_PASSWORD` 都是必填项，没有默认值，缺失或为空时 compose 直接报错退出。
- MySQL/Redis/Nacos 密码必须与 exercise-demo 中间件的实际密码一致；
  中间件改密码时两边一起改，并重启商城服务。
- `CORS_ALLOWED_ORIGINS` 写浏览器实际访问的域名（含协议，逗号分隔），
  例如 `https://shop.example.com,https://admin.example.com`。
- `.env` 已被 `.gitignore` 忽略，不要提交到 git，不要发给别人。

### 2. 一键部署

前提：exercise-demo 中间件已启动，`.env` 已填好。

```bash
./scripts/deploy.sh
```

脚本会：检查 `.env` 必填项 → 以 utf8mb4 导入 `sql/mall-init.sql` →
用主 compose + 生产覆盖层（`docker-compose.prod.yml`：自动重启、日志轮转、
内存上限、健康检查）构建启动 → 等网关变 healthy → 打印访问端口。

手动等价命令：

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.yml -f docker-compose.prod.yml ps
```

### 3. 修改管理员密码

种子管理员 `admin` 初始密码 `admin123`，**首次登录后必须立即修改**
（后台改密入口或改密接口）。重复导入 `sql/mall-init.sql` 不会把密码重置回初始值。

### 4. HTTPS 反向代理（公网入口）

所有商城端口只绑 `127.0.0.1`。公网访问不要直接把 8090（网关）或 3001（后台）
裸奔到公网，用反向代理加 HTTPS，只暴露 443。Caddy 示例（自动申请证书）：

```caddyfile
shop.example.com {
    reverse_proxy 127.0.0.1:3000
}

admin.example.com {
    reverse_proxy 127.0.0.1:3001
}
```

前台/后台的 nginx 已把 `/api/` 代理到网关，所以不需要单独暴露 8090。
同时把 `.env` 的 `CORS_ALLOWED_ORIGINS` 改成上面两个 https 域名。
后台域名建议再加一层访问控制（Caddy basic_auth 或 IP 白名单）。

### 5. 备份与恢复

```bash
./scripts/backup.sh    # 导出三个商城库到 backups/mall-时间.sql.gz，保留最近 7 份
```

建议用 cron 每天跑一次，并把 `backups/` 同步到另一台机器或对象存储
（备份和数据库在同一块盘上不算备份）。恢复：

```bash
gunzip -c backups/mall-20261225-120000.sql.gz | \
  docker exec -i exercise-mysql mysql --default-character-set=utf8mb4 -uroot -p
```

### 6. 日志

生产覆盖层已配日志轮转（单文件 10m、保留 3 份）。查看：

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml logs -f mall-order-service
docker compose -f docker-compose.yml -f docker-compose.prod.yml ps   # 看健康状态
```

### 7. 中文乱码注意事项

导入 SQL 必须带 `--default-character-set=utf8mb4`，脚本开头也有
`SET NAMES utf8mb4;`。不带字符集导入时，分类名、商品名等中文会变成乱码，
而且是写进数据库的乱码，事后只能清库重导。

### 8. 扩容与单机版边界（诚实说明）

- 商城 4 个后端和 2 个前端都是无状态的，可以多副本扩容
  （去掉 `container_name`、端口改随机映射，前面加负载均衡即可）。
- **中间件目前是单机版**：MySQL、Redis、Nacos、RocketMQ、Seata 各一个容器，
  复用的是 exercise-demo 那套。真上生产，中间件需要集群化
  （MySQL 主从/云数据库、Redis 哨兵/集群、Nacos 集群、RocketMQ 集群），
  这不在本项目范围内。
- **支付是模拟支付**，点支付直接变已支付，没有对接真实渠道。
  接微信支付/支付宝需要商户号、证书和公网回调域名，不在本次范围。
- 当前形态适合：单机小流量正式使用、演示、练手。不要把它当成已过
  高可用/容灾验收的生产系统。

## 安全提醒

- 密钥全部走 `.env`，代码和 compose 里没有默认密码；上公网前确认
  `.env` 里都是强随机值，管理员密码已改。
- 端口只绑 127.0.0.1，公网只暴露反向代理的 443；
  不要把 Nacos 控制台（8848）公开出去。
- 支付是模拟支付，不要当真实收款商城用。

## 停止

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml down
# 数据在 exercise-demo 的 MySQL 卷里，不受影响
```
