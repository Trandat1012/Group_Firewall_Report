FROM eclipse-temurin:21-jdk-jammy AS builder
WORKDIR /app

COPY .mvn/ .mvn
COPY mvnw pom.xml ./
COPY backend/gym-api/pom.xml ./backend/gym-api/

RUN sed -i 's/\r$//' ./mvnw && chmod +x ./mvnw && ./mvnw -B -pl backend/gym-api dependency:go-offline

COPY backend/gym-api/src ./backend/gym-api/src
RUN ./mvnw -B -pl backend/gym-api clean package -DskipTests

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

RUN addgroup --system spring && adduser --system --ingroup spring spring
USER spring:spring

COPY --from=builder /app/backend/gym-api/target/*.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]