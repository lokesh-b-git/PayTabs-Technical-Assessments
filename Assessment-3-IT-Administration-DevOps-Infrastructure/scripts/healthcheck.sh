#!/bin/bash

echo "========================================"
echo "       SYSTEM HEALTH CHECK REPORT"
echo "========================================"

echo ""
echo "Hostname: $(hostname)"
echo "Uptime: $(uptime -p)"

echo ""
echo "CPU Usage:"
top -bn1 | grep "Cpu(s)" | head -n 1

echo ""
echo "Memory Usage:"
free -h

echo ""
echo "Disk Usage:"
df -h /

echo ""
echo "Top 5 Memory-Consuming Processes:"
ps -eo pid,comm,%mem --sort=-%mem | head -n 6

echo ""
echo "Service Status:"
for service in nginx ssh rsyslog prometheus-node-exporter; do
    printf "%-30s %s\n" "$service" "$(systemctl is-active "$service")"
done

echo ""
echo "========================================"
echo "       HEALTH CHECK COMPLETED"
echo "========================================"
