#!/usr/bin/env bash
# exercise-demo 冒烟测试：依次验证查商品、下单成功、通知到达、余额不足回滚。
# 用法：bash scripts/smoke-test.sh
# 可选环境变量：BASE_URL（默认 http://127.0.0.1:8080）
set -u

BASE_URL="${BASE_URL:-http://127.0.0.1:8080}"
STEP=0
FAILED=0

say()  { printf '\n=== %s ===\n' "$1"; }
info() { printf '%s\n' "$1"; }
fail() { printf '✗ 失败：%s\n' "$1"; FAILED=1; }
pass() { printf '✓ 通过：%s\n' "$1"; }

# 发请求，把响应体打印出来，并设置全局变量 BODY 和 HTTP_CODE
# 用法：request METHOD PATH [JSON_BODY]
request() {
  local method="$1" path="$2" data="${3:-}"
  local raw
  if [ -n "$data" ]; then
    raw="$(curl -sS -m 15 -w '\n%{http_code}' -X "$method" \
      -H 'Content-Type: application/json' -d "$data" \
      "${BASE_URL}${path}" 2>&1)"
  else
    raw="$(curl -sS -m 15 -w '\n%{http_code}' -X "$method" \
      "${BASE_URL}${path}" 2>&1)"
  fi
  HTTP_CODE="$(printf '%s' "$raw" | tail -n 1)"
  BODY="$(printf '%s' "$raw" | sed '$d')"
  # tail 拿到的不是三位数字，说明 curl 本身失败（如连不上）
  case "$HTTP_CODE" in
    [0-9][0-9][0-9]) ;;
    *) BODY="$raw"; HTTP_CODE="000" ;;
  esac
  printf 'HTTP %s\n%s\n' "$HTTP_CODE" "$BODY"
}

# 从 JSON 里取一个数字字段：优先 python3，没有就用 grep
# 用法：json_num "$BODY" stock
json_num() {
  local json="$1" field="$2" val=""
  if command -v python3 >/dev/null 2>&1; then
    val="$(printf '%s' "$json" | python3 -c '
import json, sys
field = sys.argv[1]
try:
    data = json.load(sys.stdin)
except Exception:
    sys.exit(0)
def find(obj):
    if isinstance(obj, dict):
        if field in obj and isinstance(obj[field], (int, float)):
            return obj[field]
        for v in obj.values():
            r = find(v)
            if r is not None:
                return r
    elif isinstance(obj, list):
        for v in obj:
            r = find(v)
            if r is not None:
                return r
    return None
r = find(data)
if r is not None:
    print(int(r) if float(r).is_integer() else r)
' "$field" 2>/dev/null)"
  fi
  if [ -z "$val" ]; then
    val="$(printf '%s' "$json" | grep -o "\"${field}\"[[:space:]]*:[[:space:]]*-\{0,1\}[0-9.]*" | head -n 1 | grep -o -- '-\{0,1\}[0-9.]*$')"
  fi
  printf '%s' "$val"
}

is_2xx() { case "$1" in 2*) return 0 ;; *) return 1 ;; esac; }

# ---------- 步骤 1：查商品 1 ----------
STEP=1
say "步骤 ${STEP}：查商品 1（GET /api/products/1）"
request GET /api/products/1
if is_2xx "$HTTP_CODE"; then
  pass "商品查询成功"
else
  fail "商品查询返回 HTTP ${HTTP_CODE}，服务可能还没就绪，先 docker compose ps 看状态"
  echo; echo "冒烟测试失败（步骤 ${STEP}）"; exit 1
fi
STOCK_BEFORE="$(json_num "$BODY" stock)"
info "下单前库存 stock=${STOCK_BEFORE:-未知}"

# ---------- 步骤 2：用户 1 下单成功 ----------
STEP=2
say "步骤 ${STEP}：用户1 下单 商品1 x1（POST /api/orders）"
request POST /api/orders '{"userId":1,"productId":1,"count":1}'
if is_2xx "$HTTP_CODE"; then
  pass "下单接口返回成功"
else
  fail "下单返回 HTTP ${HTTP_CODE}"
  echo; echo "冒烟测试失败（步骤 ${STEP}）"; exit 1
fi
if printf '%s' "$BODY" | grep -qi 'PAID'; then
  pass "订单状态为 PAID"
else
  info "（响应里没找到 PAID 字样，请人工确认订单状态字段）"
fi
ORDER_ID="$(json_num "$BODY" id)"
info "订单 id=${ORDER_ID:-未知}"

# ---------- 步骤 3：查通知（异步，轮询等待） ----------
STEP=3
say "步骤 ${STEP}：查通知列表（GET /api/notifications，最多等 15 秒）"
NOTI_OK=0
for i in $(seq 1 15); do
  request GET /api/notifications
  if is_2xx "$HTTP_CODE" && printf '%s' "$BODY" | grep -qiE 'order|订单'; then
    NOTI_OK=1
    break
  fi
  info "通知还没到，1 秒后重试（${i}/15）..."
  sleep 1
done
if [ "$NOTI_OK" = "1" ]; then
  pass "通知列表里出现了订单通知，RocketMQ 链路通"
else
  fail "15 秒内通知列表仍无订单通知，查 notification-service 日志和 RocketMQ Broker"
fi

# ---------- 步骤 4：用户 2 下单预期失败 ----------
STEP=4
say "步骤 ${STEP}：用户2（余额10）下单 商品1（100元），预期失败并回滚"
# 先记下失败下单前的库存，事后对比
request GET /api/products/1 >/dev/null
STOCK_PRE_FAIL="$(json_num "$BODY" stock)"
info "失败下单前库存 stock=${STOCK_PRE_FAIL:-未知}"

request POST /api/orders '{"userId":2,"productId":1,"count":1}'
if is_2xx "$HTTP_CODE" && ! printf '%s' "$BODY" | grep -qiE 'fail|error|insufficient|余额|失败|不足'; then
  fail "用户2 余额不足却下单成功了（HTTP ${HTTP_CODE}），Seata/扣余额逻辑有问题"
else
  pass "用户2 下单如预期失败（HTTP ${HTTP_CODE}）"
fi

# ---------- 步骤 5：复查库存与余额 ----------
STEP=5
say "步骤 ${STEP}：复查商品1 库存和用户2 余额（应与失败下单前一致）"
request GET /api/products/1
STOCK_AFTER="$(json_num "$BODY" stock)"
info "失败下单后库存 stock=${STOCK_AFTER:-未知}"
if [ -n "$STOCK_PRE_FAIL" ] && [ -n "$STOCK_AFTER" ]; then
  if [ "$STOCK_PRE_FAIL" = "$STOCK_AFTER" ]; then
    pass "库存未被扣减，Seata 回滚生效"
  else
    fail "库存从 ${STOCK_PRE_FAIL} 变成了 ${STOCK_AFTER}，回滚没生效"
  fi
else
  info "（没解析到 stock 字段，请人工对比上面两次商品响应）"
fi

# 顺带核对成功下单确实扣了库存
if [ -n "$STOCK_BEFORE" ] && [ -n "$STOCK_PRE_FAIL" ]; then
  if [ "$STOCK_PRE_FAIL" -eq $((STOCK_BEFORE - 1)) ] 2>/dev/null; then
    pass "成功下单后库存确实减了 1（${STOCK_BEFORE} -> ${STOCK_PRE_FAIL}）"
  else
    info "（成功下单前后库存 ${STOCK_BEFORE} -> ${STOCK_PRE_FAIL}，与预期减 1 不符，请人工确认）"
  fi
fi

request GET /api/accounts/2
BALANCE2="$(json_num "$BODY" money)"
info "用户2 余额 money=${BALANCE2:-未知}"
if [ "$BALANCE2" = "10" ]; then
  pass "用户2 余额仍是 10，未被误扣"
elif [ -n "$BALANCE2" ]; then
  fail "用户2 余额是 ${BALANCE2}，预期 10（若你之前手动改过数据可忽略）"
else
  info "（没解析到 money 字段，请人工确认上面响应）"
fi

# ---------- 汇总 ----------
echo
if [ "$FAILED" = "0" ]; then
  echo "✓ 冒烟测试全部通过：查商品、下单、通知、回滚都正常。"
  exit 0
else
  echo "✗ 冒烟测试有失败项，见上面标 ✗ 的步骤。"
  exit 1
fi
