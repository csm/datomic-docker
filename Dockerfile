FROM alpine AS downloader

RUN wget -q -O /tmp/datomic-pro.zip https://datomic-pro-downloads.s3.amazonaws.com/1.0.7482/datomic-pro-1.0.7482.zip \
    && unzip /tmp/datomic-pro.zip -d /tmp \
    && mv /tmp/datomic-pro-1.0.7482 /tmp/datomic

FROM --platform=linux/amd64 babashka/babashka:alpine AS babashka

FROM --platform=linux/amd64 eclipse-temurin:17-alpine

RUN apk add --no-cache bash

COPY --from=babashka /bin/bb /bin/bb
COPY --from=downloader /tmp/datomic /opt/datomic

COPY bb.edn /opt/datomic/docker/
COPY src/ /opt/datomic/docker/src/
COPY conf/ /opt/datomic/conf/
