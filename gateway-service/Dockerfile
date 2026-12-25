# 多阶段构建：构建上下文是仓库根目录
# 例：docker build -f gateway-service/Dockerfile -t mall/gateway-service .

# 第一阶段：用 Maven + JDK17 打包本模块（-am 连带构建依赖的父工程）
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY . .
RUN mvn -pl gateway-service -am package -DskipTests

# 第二阶段：只用 JRE 运行，镜像更小
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/gateway-service/target/gateway-service.jar /app/app.jar
EXPOSE 8090
# JAVA_OPTS 由 docker-compose 注入（如 -Xms128m -Xmx256m），用 sh -c 才能展开变量
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
