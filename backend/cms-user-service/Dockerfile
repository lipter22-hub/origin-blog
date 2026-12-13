# 用户域服务镜像（阶段 5.5a）
#
# 设计与其他服务一致：**宿主机打包，镜像只装 jar**（单阶段）。
# 部署顺序：
#   1) 仓库根执行 .\build.ps1（或 cd backend; mvn clean package -DskipTests）
#   2) docker compose ... build user-service
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# 构建上下文是 backend/cms-user-service（见 docker-compose.prod.yml）
COPY target/*.jar app.jar

# 业务端口 8086 + 独立管理端口 9086（见 application.yml）
EXPOSE 8086 9086

ENTRYPOINT ["java", "-jar", "app.jar", "--spring.profiles.active=docker"]
