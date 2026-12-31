# Imagen de la app en dos etapas: compila con el JDK y corre con el JRE.
# Las imágenes van fijadas por digest; Dependabot propone las nuevas.
# Java 21 (LTS), el mismo de <java.version> en pom.xml y del CI.
# Las pruebas no se corren aquí porque ya las corre CI en cada PR.

FROM eclipse-temurin:21-jdk-noble@sha256:94b1944cddd1829ecf6adec6f7b0dd9eb8727320d91309cf053ee9429baf5630 AS compilacion
WORKDIR /fuente
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -B -ntp -q dependency:go-offline
COPY src/ src/
RUN ./mvnw -B -ntp -q -DskipTests -Dspotless.check.skip=true -Djacoco.skip=true package \
    && cp target/agenda-virtual-contactos-*.jar /fuente/app.jar

FROM eclipse-temurin:21-jre-noble@sha256:24993b031606539deb2743c4623a63285995177fcabbf8f99378a241dddab5f7
# Usuario sin privilegios: el proceso nunca corre como root.
RUN groupadd --system agenda && useradd --system --gid agenda --no-create-home --shell /usr/sbin/nologin agenda
WORKDIR /app
COPY --from=compilacion --chown=root:root /fuente/app.jar app.jar
USER agenda
ENV SPRING_PROFILES_ACTIVE=prod \
    PORT=9090
EXPOSE 9090
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
