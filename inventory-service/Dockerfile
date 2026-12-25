# 多阶段构建：构建上下文是仓库根目录
# 例：docker build -f inventory-service/Dockerfile -t exercise/inventory-service .

# 第一阶段：用 Maven + JDK17 打包本模块（-am 连带构建依赖的父工程）
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY . .
RUN mvn -pl inventory-service -am package -DskipTests

# 第二阶段：只用 JRE 运行，镜像更小
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/inventory-service/target/inventory-service.jar /app/app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
