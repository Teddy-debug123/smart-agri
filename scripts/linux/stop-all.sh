#!/bin/bash
# 停止智慧农业系统全部服务
APP_DIR=/opt/smart-agri/logs
for f in "$APP_DIR"/*.pid; do
  [ -e "$f" ] || continue
  name=$(basename "$f" .pid)
  pid=$(cat "$f")
  if kill -0 "$pid" 2>/dev/null; then
    kill "$pid" && echo "已停止 $name (PID $pid)"
  else
    echo "$name 未运行"
  fi
  rm -f "$f"
done
