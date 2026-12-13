# 内容域服务镜像（阶段 4.2）
#
# 与其它服务一致：宿主机打包，镜像只装 jar（Docker 内不跑 Maven，见 HANDOFF §11.44）。
#
# 构建：
#   1) .\build.ps1
#   2) docker compose ... build content-service  （Step 6 接进 compose）

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

COPY target/*.jar app.jar

# 业务端口 8083 + 独立管理端口 9083（见 application.yml）
EXPOSE 8083 9083

ENTRYPOINT ["java", "-jar", "app.jar", "--spring.profiles.active=docker"]