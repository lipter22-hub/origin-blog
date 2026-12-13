# AI 能力服务镜像（阶段 3.4，3.3 修订）
#
# 设计：**宿主机打包，镜像只装 jar**（单阶段）。
#
# 为什么不在镜像里跑 Maven：
#   实测这台机器的 Docker 网络访问外网 Maven 仓库不稳定：
#     直连 Central → Premature end of Content-Length
#     走阿里云镜像 → bad_record_mac (TLS Tag mismatch)
#   宿主机有本地仓库，构建 10 秒完成；镜像只负责"装 jar + 运行"。
#
# ⚠️ 3.3 修订两处：
#   1) 构建上下文从 backend/ 改成 backend/cms-ai-service（只装 jar）
#   2) ENTRYPOINT 补 --spring.profiles.active=docker —— 3.3 新增的
#      application-docker.yml（Nacos 用容器名、discovery.ip 自动探测、
#      server.address=0.0.0.0）必须激活，否则容器内会绑 127.0.0.1 且连不上 Nacos
#
# 部署顺序：
#   1) 仓库根执行 .\build.ps1
#   2) docker compose ... build ai-service

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

COPY target/*.jar app.jar

# 业务端口 8085 + 独立管理端口 9085（见 application.yml）
EXPOSE 8085 9085

ENTRYPOINT ["java", "-jar", "app.jar", "--spring.profiles.active=docker"]
