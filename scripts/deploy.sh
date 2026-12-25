#!/usr/bin/env bash
# 商城一键部署（生产覆盖层）：检查 .env -> 导入数据库 -> 构建并启动 -> 等网关健康。
# 用法：./scripts/deploy.sh
# 前提：exercise-demo 的中间件（mysql/redis/nacos/rocketmq/seata）已启动，
#       且 .env 已按 .env.example 填好真实密钥。
set -euo pipefail

# 切到项目根目录（脚本在 scripts/ 下）
cd "$(dirname "$0")/.."

# 1. 检查 .env 存在且必填项不为空
if [ ! -f .env ]; then
  echo "错误：找不到 .env。先执行 cp .env.example .env 并填入真实密钥" >&2
  echo "生成强密钥：openssl rand -hex 32" >&2
  exit 1
fi
for key in JWT_SECRET INTERNAL_TOKEN MYSQL_ROOT_PASSWORD REDIS_PASSWORD NACOS_PASSWORD; do
  value="$(grep -E "^${key}=" .env | tail -1 | cut -d= -f2- || true)"
  if [ -z "$value" ]; then
    echo "错误：.env 里 $key 为空，请填入真实值" >&2
    exit 1
  fi
done
MYSQL_ROOT_PASSWORD="$(grep -E '^MYSQL_ROOT_PASSWORD=' .env | tail -1 | cut -d= -f2-)"

# 2. 导入数据库（幂等脚本，可重复执行；必须 utf8mb4，否则中文乱码）
echo "导入数据库 sql/mall-init.sql ..."
docker exec -i -e MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exercise-mysql \
  mysql --default-character-set=utf8mb4 -uroot < sql/mall-init.sql

# 3. 构建并启动（主 compose + 生产覆盖层）
echo "构建并启动商城服务 ..."
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build

# 4. 等待网关健康（最多约 3 分钟）
echo "等待网关健康 ..."
for i in $(seq 1 36); do
  status="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' mall-gateway-service 2>/dev/null || echo none)"
  if [ "$status" = "healthy" ]; then
    echo "网关已健康。"
    break
  fi
  if [ "$i" = "36" ]; then
    echo "警告：网关在 3 分钟内未变 healthy，当前状态 $status" >&2
    echo "看日志排查：docker compose -f docker-compose.yml -f docker-compose.prod.yml logs -f mall-gateway-service" >&2
    exit 1
  fi
  sleep 5
done

docker compose -f docker-compose.yml -f docker-compose.prod.yml ps

cat <<'EOF'

部署完成，访问端口（都只绑 127.0.0.1，公网访问请走 HTTPS 反向代理，见 README）：
  商城前台  http://127.0.0.1:3000
  商城后台  http://127.0.0.1:3001
  API 网关  http://127.0.0.1:8090
提醒：管理员 admin 初始密码 admin123，首次登录后必须立即修改。
EOF
