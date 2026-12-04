# Assessment 3: IT Administration, DevOps & Infrastructure

## 1. Overview
This project demonstrates Linux administration, security hardening, web hosting, monitoring, troubleshooting, automation and Docker deployment.

Environment:
- Ubuntu 26.04.1 LTS on Windows 11 WSL2
- Nginx Web Server
- Prometheus Node Exporter
- Docker Engine
- UFW Firewall
- Bash Automation

## 2. Architecture
Users -> Network -> Nginx (Port 80) -> Website Files
Ubuntu Linux Server -> Node Exporter (Port 9100)
Ubuntu Linux Server -> Docker -> Nginx Container (Port 8080)

## 3. Linux Administration
Created two users:
- adminuser: sudo privileges for administration.
- appuser: standard application user.

SSH security:
- Installed OpenSSH.
- Generated Ed25519 SSH keys.
- Configured public-key authentication.
- Disabled root SSH login.
- Validated SSH configuration.
- Successfully tested key-based login.

Password authentication remains enabled.

## 4. Password Policy
Configured:
- Minimum password length: 12.
- Minimum character classes: 3.
- Maximum repeated characters: 3.
- Retry limit: 3.

Configuration: configs/pwquality.conf

## 5. Firewall
Configured UFW:
- Default incoming: DENY.
- Default outgoing: ALLOW.
- Allowed inbound TCP ports: 22, 80 and 443.
- Firewall logging enabled.

Evidence: outputs/ufw-status.txt

## 6. Nginx Web Hosting
Installed and enabled Nginx.

- Website: /var/www/assessment/index.html
- Hostname: assessment.local
- HTTP port: 80
- Access log: /var/log/nginx/assessment_access.log
- Error log: /var/log/nginx/assessment_error.log

Configured a virtual host and hostname resolution in Ubuntu /etc/hosts.

Verified using nginx configuration testing, systemctl and curl.
The website returned HTTP 200 OK.

## 7. Monitoring
Installed Prometheus Node Exporter.

Metrics endpoint: http://localhost:9100/metrics

Verified:
- CPU metrics.
- Available memory.
- Filesystem available space.
- Network receive traffic.
- System boot time.

Checked Nginx, SSH, rsyslog and Node Exporter service status using systemd.

Evidence: outputs/node-exporter-metrics.txt

## 8. Troubleshooting Exercise

Problem: Website became unreachable.

Investigation:
- Tested website using curl.
- Checked Nginx service status.
- Checked port 80 using ss.
- Examined system logs using journalctl.

Root cause: Nginx service was stopped and no process was listening on port 80.

Resolution: Restarted Nginx using systemctl.

Result: Nginx became active and the website returned HTTP 200 OK.

Evidence: outputs/nginx-journal.txt

## 9. Automation
Created scripts/healthcheck.sh.

The script reports:
- Hostname and uptime.
- CPU usage.
- Memory usage.
- Disk usage.
- Top five memory-consuming processes.
- Nginx, SSH, rsyslog and Node Exporter service status.

Evidence: outputs/healthcheck-output.txt

## 10. Docker Deployment
Installed Docker Engine and deployed the official Nginx image.

Command:
sudo docker run -d --name nginx -p 127.0.0.1:8080:80 --restart unless-stopped nginx

Docker concepts:
- Image: Packaged application template.
- Container: Running instance of an image.
- Port mapping: 127.0.0.1:8080:80 maps localhost port 8080 to container port 80.
- Logs: Available using docker logs.
- Restart policy: unless-stopped automatically restarts the container unless explicitly stopped.

Verified container status, logs and HTTP 200 OK response.

Evidence:
- outputs/docker-containers.txt
- outputs/docker-nginx-logs.txt
- outputs/docker-nginx-test.txt

## 11. Project Structure
- README.md
- configs/
- docs/
- outputs/
- screenshots/
- scripts/healthcheck.sh

## 12. Conclusion
Successfully implemented and tested Linux user administration, SSH security, password policies, firewall configuration, Nginx web hosting, Node Exporter monitoring, troubleshooting, Bash automation and Docker deployment.

The project was implemented and verified in an Ubuntu WSL2 environment.

## 13. Final Validation Results

The following services were verified using systemd:

| Service | Status |
|---|---|
| Nginx | Active |
| SSH | Active |
| Rsyslog | Active |
| Prometheus Node Exporter | Active |

### Security Validation

- Root SSH login: Disabled.
- Public-key authentication: Enabled and tested.
- Password authentication: Enabled.
- PAM password quality module: Integrated.
- Firewall: Active with inbound TCP ports 22, 80 and 443 allowed.

### Web Server Validation

- Nginx configuration test: Successful.
- assessment.local: HTTP 200 OK.
- Website IP access: HTTP 200 OK.

### Docker Validation

- Nginx container: Running.
- Container port: 80.
- Host port: 8080.
- HTTP response: 200 OK.
- Container logs: Verified.

## 14. Evidence and Documentation

- Architecture diagram: docs/architecture.md
- SSH configuration: configs/99-assessment.conf
- Nginx configuration: configs/nginx-assessment.conf
- Password policy: configs/pwquality.conf
- Firewall evidence: outputs/firewall-status.txt
- Monitoring evidence: outputs/node-exporter-metrics.txt
- Health-check output: outputs/healthcheck-output.txt
- Troubleshooting evidence: outputs/troubleshooting-evidence.txt
- Docker evidence: outputs/docker-containers-final.txt
- Automation script: scripts/healthcheck.sh

## 15. Environment Note

This assessment was implemented in Ubuntu running under WSL2 rather than on a separate cloud or physical server. The firewall, Linux services, web hosting, monitoring and Docker deployment were configured and tested in this environment.
