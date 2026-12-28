FROM eclipse-temurin:17-jre AS builder
WORKDIR /builder
COPY build/libs/binance-price-service-*.jar binance-price-service.jar
RUN java -Djarmode=tools -jar binance-price-service.jar extract \
    --layers --launcher --destination /extracted

FROM eclipse-temurin:17-jre AS runtime
WORKDIR /application

RUN groupadd --gid 10001 app \
     && useradd --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app

COPY --from=builder /extracted/dependencies/ ./
COPY --from=builder /extracted/spring-boot-loader/ ./
COPY --from=builder /extracted/snapshot-dependencies/ ./
COPY --from=builder /extracted/application/ ./

EXPOSE 8080
USER 10001:10001
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
