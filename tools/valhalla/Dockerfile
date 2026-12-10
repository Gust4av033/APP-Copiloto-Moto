# Immutable upstream linux/amd64 image. Local development only; no paid service.
FROM ghcr.io/valhalla/valhalla@sha256:477e57f527d31464ca0bf76902d6729e9efe5293e0f226e3297385f6effd2de0
USER root
RUN apt-get update && apt-get install -y --no-install-recommends osmium-tool && rm -rf /var/lib/apt/lists/*
COPY build-and-serve.sh /opt/app-route/build-and-serve.sh
ENTRYPOINT ["sh", "/opt/app-route/build-and-serve.sh"]
