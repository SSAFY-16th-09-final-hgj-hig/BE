# The workflow stages app.jar and receipts/.keep in an isolated build context.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --chown=10001:10001 app.jar /app/app.jar
COPY --chown=10001:10001 receipts/ /app/receipts/
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
