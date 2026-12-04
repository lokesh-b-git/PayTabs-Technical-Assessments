# System Architecture

## Environment
Ubuntu 26.04.1 LTS running on Windows 11 WSL2.

## Architecture Diagram

                 USERS / WEB BROWSER
                         |
                         v
                   NETWORK / HTTP
                         |
                         v
              UBUNTU LINUX SERVER (WSL2)
              +--------------------------+
              |                          |
              |    NGINX WEB SERVER      |
              |        PORT 80           |
              |           |              |
              |           v              |
              |    WEBSITE FILES         |
              |  /var/www/assessment     |
              |                          |
              |    NODE EXPORTER         |
              |        PORT 9100         |
              |                          |
              |    DOCKER ENGINE         |
              |           |              |
              |           v              |
              |    NGINX CONTAINER       |
              |        PORT 8080         |
              +--------------------------+

## Components

| Component | Purpose | Port |
|---|---|---|
| Ubuntu Linux | Server operating system | - |
| SSH | Remote administration | 22 |
| Nginx | Website hosting | 80 |
| HTTPS | Secure web traffic | 443 |
| Node Exporter | System metrics | 9100 |
| Docker Nginx | Containerized web server | 8080 |

## Network Configuration

- Hostname: assessment.local
- Website root: /var/www/assessment
- Hostname configured in Ubuntu /etc/hosts.
- WSL2 IP address may change after restarting WSL.

## Security

- Separate adminuser and appuser accounts.
- SSH public-key authentication tested.
- Root SSH login disabled.
- Password quality policy configured.
- UFW denies incoming traffic by default.
- Inbound TCP ports 22, 80 and 443 allowed.
