# 多阶段构建：构建上下文是仓库根目录
# 例：docker build -f notification-service/Dockerfile -t exercise/notification-service .

# 第一阶段：用 Maven + JDK17 打包本模块（-am 连带构建依赖的父工程）
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY . .
RUN mvn -pl notification-service -am package -DskipTests

# 第二阶段：只用 JRE 运行，镜像更小
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/notification-service/target/notification-service.jar /app/app.jar
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
