FROM nginx:1.27-alpine
RUN apk add --no-cache openssl
COPY 99-ensure-certs.sh /docker-entrypoint.d/99-ensure-certs.sh
RUN chmod +x /docker-entrypoint.d/99-ensure-certs.sh
COPY nginx.conf /etc/nginx/nginx.conf
EXPOSE 80 443
HEALTHCHECK --interval=15s --timeout=5s --start-period=10s --retries=3 \
  CMD wget -qO- --no-check-certificate https://127.0.0.1/api/public/health || exit 1
