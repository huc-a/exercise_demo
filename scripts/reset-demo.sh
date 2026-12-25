#!/usr/bin/env bash
# exercise-demo 重置演示数据：
#   docker compose down -v 删除全部数据卷，再 up -d --build 重新初始化。
# 警告：这会删掉 MySQL 全部数据、Redis 数据、Nacos 里手动建的配置、
#       RocketMQ 未消费消息，恢复到种子数据状态，不可撤销。
# 用法：bash scripts/reset-demo.sh
set -u

# 切到项目根目录（脚本所在目录的上一级），保证在哪执行都行
cd "$(dirname "$0")/.." || exit 1

# 兼容 docker compose v2 和旧版 docker-compose
if docker compose version >/dev/null 2>&1; then
  COMPOSE="docker compose"
elif command -v docker-compose >/dev/null 2>&1; then
  COMPOSE="docker-compose"
else
  echo "✗ 没找到 docker compose，请先安装 Docker。"
  exit 1
fi

cat <<'EOF'
============================================================
警告：即将重置 exercise-demo 演示数据
------------------------------------------------------------
这会执行 docker compose down -v，删除全部数据卷，包括：
  - MySQL 全部数据（订单、库存、余额回到种子数据）
  - Redis 数据（商品缓存、通知列表清空）
  - Nacos 里手动新建的配置
  - RocketMQ 未消费的消息
删除后不可恢复。之后会重新构建并启动全部容器。
============================================================
EOF

printf '确认重置请输入 yes 后回车（其他任意输入取消）：'
read -r ANSWER
if [ "$ANSWER" != "yes" ]; then
  echo "已取消，没有做任何改动。"
  exit 0
fi

echo
echo "==> 停止容器并删除数据卷..."
# shellcheck disable=SC2086
$COMPOSE down -v || { echo "✗ down -v 失败"; exit 1; }

echo
echo "==> 重新构建并启动（首次或改过代码时会慢一些）..."
# shellcheck disable=SC2086
$COMPOSE up -d --build || { echo "✗ up 失败，用 $COMPOSE logs 看报错"; exit 1; }

echo
echo "==> 等待网关就绪（最多 180 秒）..."
BASE_URL="${BASE_URL:-http://127.0.0.1:8080}"
READY=0
for i in $(seq 1 36); do
  if curl -sS -m 5 "${BASE_URL}/api/products/1" >/dev/null 2>&1; then
    READY=1
    break
  fi
  printf '等待中...（%s/36）\n' "$i"
  sleep 5
done

echo
# shellcheck disable=SC2086
$COMPOSE ps
echo
if [ "$READY" = "1" ]; then
  echo "✓ 重置完成，网关已就绪：${BASE_URL}"
  echo "  跑一遍冒烟测试验证：bash scripts/smoke-test.sh"
else
  echo "△ 容器已启动但网关 180 秒内还没响应，可能还在初始化。"
  echo "  看日志排查：$COMPOSE logs -f order-service"
  echo "  稍后再试：curl ${BASE_URL}/api/products/1"
  exit 1
fi
