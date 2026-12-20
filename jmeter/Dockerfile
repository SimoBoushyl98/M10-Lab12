# Image Apache JMeter 5.6.3 (mode non-GUI) pour lancer les scénarios du LAB 12 depuis le réseau Docker du banc d'essai.
FROM eclipse-temurin:21-jre-alpine

ARG JMETER_VERSION=5.6.3
ARG JMETER_URL=https://archive.apache.org/dist/jmeter/binaries/apache-jmeter-${JMETER_VERSION}.tgz

# Téléchargement depuis l'archive officielle Apache, vérification SHA-512, puis extraction dans /opt
RUN apk add --no-cache curl \
    && curl -fsSLo /tmp/jmeter.tgz "${JMETER_URL}" \
    && curl -fsSLo /tmp/jmeter.tgz.sha512 "${JMETER_URL}.sha512" \
    && echo "$(cut -d' ' -f1 /tmp/jmeter.tgz.sha512)  /tmp/jmeter.tgz" | sha512sum -c - \
    && tar -xzf /tmp/jmeter.tgz -C /opt \
    && ln -s /opt/apache-jmeter-${JMETER_VERSION}/bin/jmeter /usr/local/bin/jmeter \
    && rm -f /tmp/jmeter.tgz /tmp/jmeter.tgz.sha512

WORKDIR /tests
ENTRYPOINT ["jmeter"]
