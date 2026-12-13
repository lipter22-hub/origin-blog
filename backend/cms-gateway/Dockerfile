# 网关镜像（阶段 3.3）
#
# 设计：**宿主机打包，镜像只装 jar**（单阶段）。
#
# 为什么不在镜像里跑 Maven：
#   实测这台机器的 Docker 网络访问外网 Maven 仓库不稳定：
#     直连 Central → Premature end of Content-Length
#     走阿里云镜像 → bad_record_mac (TLS Tag mismatch)
#   而宿主机 Maven 有本地仓库 + 镜像，构建 10 秒完成。
#   把"编译"和"打包镜像"拆开，构建才可重复、可离线。
#
# 所以部署顺序是：
#   1) 仓库根执行 .\build.ps1        （或 cd backend; mvn clean package -DskipTests）
#   2) docker compose ... build gateway
#
# 企业里也可以保留"镜像内构建"，但那时通常配内网 Nexus + 稳定的构建网络。

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# 构建上下文是 backend/cms-gateway（见 docker-compose.prod.yml）
COPY target/*.jar app.jar

# 业务端口 8080 + 独立管理端口 9080（见 application.yml）
EXPOSE 8080 9080

# docker profile：Nacos 用容器名、服务发现 IP 自动探测（见 application-docker.yml）
ENTRYPOINT ["java", "-jar", "app.jar", "--spring.profiles.active=docker"]
