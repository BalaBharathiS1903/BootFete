FROM node:20-alpine AS build
WORKDIR /app/frontend
COPY frontend/package*.json ./
COPY frontend/otp-ui/package*.json ./otp-ui/
RUN --mount=type=cache,target=/root/.npm npm ci --ignore-scripts --no-audit --no-fund \
    && npm ci --prefix otp-ui --no-audit --no-fund
COPY frontend/ .
COPY backend/src/main/resources/festival.json /app/backend/src/main/resources/festival.json
ARG VITE_API_BASE_URL=/api
ARG VITE_FIREBASE_PROJECT_ID
ARG VITE_FIREBASE_APP_ID
ARG VITE_FIREBASE_API_KEY
ARG VITE_FIREBASE_MESSAGING_SENDER_ID
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL
RUN npm run build

FROM nginx:1.27-alpine
COPY --from=build /app/frontend/dist /usr/share/nginx/html
RUN printf 'server {\n  listen 80;\n  access_log off;\n  add_header Referrer-Policy no-referrer always;\n  location / {\n    root /usr/share/nginx/html;\n    try_files $uri $uri/ /index.html;\n  }\n}\n' > /etc/nginx/conf.d/default.conf
EXPOSE 80
