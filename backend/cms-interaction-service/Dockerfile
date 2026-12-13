# 交互域服务镜像（阶段 5.5a）
#
# 设计与其他服务一致：**宿主机打包，镜像只装 jar**（单阶段）。
# 部署顺序：
#   1) 仓库根执行 .\build.ps1（或 cd backend; mvn clean package -DskipTests）
#   2) docker compose ... build interaction-service
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# 构建上下文是 backend/cms-interaction-service（见 docker-compose.prod.yml）
COPY target/*.jar app.jar

# 业务端口 8084 + 独立管理端口 9084（见 application.yml）
EXPOSE 8084 9084

ENTRYPOINT ["java", "-jar", "app.jar", "--spring.profiles.active=docker"]
