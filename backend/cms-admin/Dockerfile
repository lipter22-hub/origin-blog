# 主站镜像（阶段 3.3 修订）
#
# 设计：**宿主机打包，镜像只装 jar**（单阶段）。
#
# 为什么不在镜像里跑 Maven：
#   实测这台机器的 Docker 网络访问外网 Maven 仓库不稳定：
#     直连 Central → Premature end of Content-Length
#     走阿里云镜像 → bad_record_mac (TLS Tag mismatch)
#   而宿主机 Maven 有本地仓库，构建 10 秒完成。
#
# ⚠️ 之前这个 Dockerfile 还有个问题：只 COPY 了 core/redis 的 pom+src，
#    但主站从 3.3/3.4 起还依赖 cms-common-web / cms-api-contracts，
#    导致镜像构建根本不可能成功（最近没跑 up.ps1 -Prod 所以没暴露）。
#    改成"只装 jar"后这个问题自然消失，依赖完整性由宿主机 Maven 保证。
#
# 部署顺序：
#   1) 仓库根执行 .\build.ps1
#   2) docker compose ... build backend

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# 构建上下文是 backend/cms-admin（见 docker-compose.prod.yml）
COPY target/*.jar app.jar

# 业务端口 8081 + 独立管理端口 8082（见 application-docker.yml）
EXPOSE 8081 8082

ENTRYPOINT ["java", "-jar", "app.jar", "--spring.profiles.active=docker"]
