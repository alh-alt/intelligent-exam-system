# ===== 第一阶段：Maven 构建 =====
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app
COPY pom.xml .
# 预下载依赖（利用 Docker 层缓存）
RUN mvn dependency:go-offline -B -q || true

COPY src ./src
RUN mvn clean package -DskipTests -q

# ===== 第二阶段：运行时镜像 =====
FROM eclipse-temurin:21-jre-alpine

# 创建非 root 用户
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

WORKDIR /app
COPY --from=builder /app/target/*.jar app.jar

# 健康检查
HEALTHCHECK --interval=30s --timeout=10s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health || exit 1

EXPOSE 8080

ENTRYPOINT ["java", "-Xms256m", "-Xmx512m", "-jar", "app.jar"]
