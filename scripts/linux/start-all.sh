#!/bin/bash
# 智慧农业系统 - Linux 一键启动（虚拟机 /opt/smart-agri）
# 统一使用 192.168.228.128 作为服务注册 IP 与 Nacos 地址
APP_DIR=/opt/smart-agri
DB_PWD=${DB_PWD:-123}                 # 虚拟机 Docker MySQL 的 root 密码
NACOS_ADDR=${NACOS_ADDR:-192.168.228.128:8848}
SERVICE_IP=${SERVICE_IP:-192.168.228.128}   # 注册到 Nacos 的本机 IP
JAVA=${JAVA:-java}
JVM_OPTS=${JVM_OPTS:--Xms128m -Xmx320m -XX:+UseSerialGC}

mkdir -p "$APP_DIR/logs"

start_one() {
  name=$1
  jar="$APP_DIR/$name-1.0.0.jar"
  if [ ! -f "$jar" ]; then echo "缺少 $jar"; return 1; fi
  if [ -f "$APP_DIR/logs/$name.pid" ] && kill -0 "$(cat "$APP_DIR/logs/$name.pid")" 2>/dev/null; then
    echo "$name 已在运行 (PID $(cat "$APP_DIR/logs/$name.pid"))"; return 0
  fi
  nohup "$JAVA" $JVM_OPTS -jar "$jar" \
      --spring.datasource.password="$DB_PWD" \
      --spring.cloud.nacos.discovery.server-addr="$NACOS_ADDR" \
      --spring.cloud.nacos.discovery.ip="$SERVICE_IP" \
      > "$APP_DIR/logs/$name.log" 2>&1 &
  echo $! > "$APP_DIR/logs/$name.pid"
  echo "启动 $name (PID $!) -> 注册 $SERVICE_IP，Nacos $NACOS_ADDR"
}

for s in agri-gateway agri-user agri-farm agri-device agri-resource agri-alert agri-market agri-suitability; do
  start_one "$s"
  sleep 2
done

echo "等待启动（最多 180 秒）..."
for i in $(seq 1 36); do
  up=0
  for p in 8080 8081 8082 8083 8084 8085 8086 8087; do
    ss -lnt 2>/dev/null | grep -q ":$p " && up=$((up+1))
  done
  if [ "$up" -eq 8 ]; then break; fi
  sleep 5
done

for p in 8080 8081 8082 8083 8084 8085 8086 8087; do
  if ss -lnt 2>/dev/null | grep -q ":$p "; then echo "端口 $p UP"; else echo "端口 $p DOWN"; fi
done
