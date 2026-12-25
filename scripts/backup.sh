#!/usr/bin/env bash
# 商城数据库备份：导出 mall_user_db / mall_product_db / mall_order_db 三个库。
# 用法：./scripts/backup.sh
# 密码从环境变量 MYSQL_ROOT_PASSWORD 读取；没设置时自动从项目根目录 .env 读取。
# 产物：backups/mall-YYYYMMDD-HHMMSS.sql.gz，只保留最近 7 份，旧的自动删除。
# 恢复：gunzip -c backups/mall-XXXX.sql.gz | docker exec -i exercise-mysql \
#         mysql --default-character-set=utf8mb4 -uroot -p"$MYSQL_ROOT_PASSWORD"
set -euo pipefail

# 切到项目根目录（脚本在 scripts/ 下）
cd "$(dirname "$0")/.."

# 没传环境变量就从 .env 里读 MYSQL_ROOT_PASSWORD
if [ -z "${MYSQL_ROOT_PASSWORD:-}" ] && [ -f .env ]; then
  MYSQL_ROOT_PASSWORD="$(grep -E '^MYSQL_ROOT_PASSWORD=' .env | tail -1 | cut -d= -f2-)"
fi
if [ -z "${MYSQL_ROOT_PASSWORD:-}" ]; then
  echo "错误：未设置 MYSQL_ROOT_PASSWORD（环境变量或 .env 里都要有）" >&2
  exit 1
fi

mkdir -p backups
OUT="backups/mall-$(date +%Y%m%d-%H%M%S).sql.gz"

echo "正在备份三个商城库到 $OUT ..."
# --databases 带上建库语句，恢复时不用预先建库；--single-transaction 不锁表
docker exec -e MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exercise-mysql \
  mysqldump -uroot --default-character-set=utf8mb4 --single-transaction \
  --databases mall_user_db mall_product_db mall_order_db \
  | gzip > "$OUT"

# 只保留最近 7 份
ls -1t backups/mall-*.sql.gz | tail -n +8 | xargs -r rm -f

echo "备份完成：$OUT（$(du -h "$OUT" | cut -f1)）"
ls -1t backups/mall-*.sql.gz
