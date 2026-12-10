# Imagen de la app en dos etapas: compila con el JDK y corre con el JRE.
# Las imágenes van fijadas por digest; Dependabot propone las nuevas.
# Las pruebas no se corren aquí porque ya las corre CI en cada PR.

FROM eclipse-temurin:24-jdk-noble@sha256:dacac8e9a0df0d2bd24e702b4431132875c249930b70555ebd7ca285b5bee684 AS compilacion
WORKDIR /fuente
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -B -ntp -q dependency:go-offline
COPY src/ src/
RUN ./mvnw -B -ntp -q -DskipTests -Dspotless.check.skip=true -Djacoco.skip=true package \
    && cp target/agenda-virtual-contactos-*.jar /fuente/app.jar

FROM eclipse-temurin:24-jre-noble@sha256:b416d02335e702b0403ff280de9475a3348e29382285969c9d4e17862ce632e7
# Usuario sin privilegios: el proceso nunca corre como root.
RUN groupadd --system agenda && useradd --system --gid agenda --no-create-home --shell /usr/sbin/nologin agenda
WORKDIR /app
COPY --from=compilacion --chown=root:root /fuente/app.jar app.jar
USER agenda
ENV SPRING_PROFILES_ACTIVE=prod \
    PORT=9090
EXPOSE 9090
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
