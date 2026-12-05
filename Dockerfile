# Stage 1: compile and run Maven tests on the build server.
FROM tomcat:10.1-jdk17-temurin AS tomcat-base
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml ./
COPY src/ ./src/
RUN mvn -B -ntp clean package && test -s target/odontosync.war
# Precompile entry and clinical navigation views with the runtime Jasper version.
COPY --from=tomcat-base /usr/local/tomcat/lib/ /opt/odontosync-jasper/lib/
COPY --from=tomcat-base /usr/local/tomcat/bin/tomcat-juli.jar /opt/odontosync-jasper/bin/tomcat-juli.jar
COPY --from=tomcat-base /usr/local/tomcat/conf/ /opt/odontosync-jasper/conf/
COPY scripts/precompile-jsp.sh /build/precompile-jsp.sh
RUN sed -i 's/\r$//' /build/precompile-jsp.sh && sh /build/precompile-jsp.sh clinical

# Stage 2: Tomcat runtime. No database or email credentials in the image.
FROM tomcat-base
RUN mkdir -p /var/lib/odontosync/radiografias \
    && chown -R 10001:10001 "$CATALINA_HOME" /var/lib/odontosync
# Recognise HTTPS at the reverse proxy; use the ingress client address header.
# Tomcat retains its default internal-proxy restrictions.
RUN sed -i '/<Engine name="Catalina" defaultHost="localhost">/a\      <Valve className="org.apache.catalina.valves.RemoteIpValve" protocolHeader="X-Forwarded-Proto" protocolHeaderHttpsValue="https" remoteIpHeader="X-Envoy-External-Address" />' "$CATALINA_HOME/conf/server.xml" \
    && grep -Fq 'className="org.apache.catalina.valves.RemoteIpValve"' "$CATALINA_HOME/conf/server.xml"
COPY --from=build --chown=10001:10001 /build/target/odontosync.war /usr/local/tomcat/webapps/odontosync.war
ENV ODONTOSYNC_RADIOGRAFIAS_DIR=/var/lib/odontosync/radiografias
USER 10001:10001
EXPOSE 8080
CMD ["catalina.sh", "run"]
