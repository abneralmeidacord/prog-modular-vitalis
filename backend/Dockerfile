# Compila o backend com Maven e roda o .jar numa imagem só com o Java.
# Os testes ficam fora do build da imagem porque precisam de um MongoDB; rode-os com mvn test.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar vitalis.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "vitalis.jar"]
