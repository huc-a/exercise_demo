# 多阶段构建：构建上下文是仓库根目录
# 例：docker build -f account-service/Dockerfile -t exercise/account-service .

# 第一阶段：用 Maven + JDK17 打包本模块（-am 连带构建依赖的父工程）
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY . .
RUN mvn -pl account-service -am package -DskipTests

# 第二阶段：只用 JRE 运行，镜像更小
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/account-service/target/account-service.jar /app/app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
