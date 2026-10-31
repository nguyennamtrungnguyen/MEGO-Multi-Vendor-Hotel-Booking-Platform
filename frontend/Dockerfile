# ── Stage 1: Build React/Vite SPA ──────────────────────────────
FROM node:20-alpine AS builder
WORKDIR /app

# Cài dependencies (tận dụng Docker layer caching)
COPY package*.json ./
RUN npm ci

# Copy mã nguồn và build production
COPY . .

# Biến môi trường lúc build (mặc định /api để đi qua Nginx reverse proxy)
ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL

RUN npm run build

# ── Stage 2: Production Nginx Server ───────────────────────────
FROM nginx:alpine

# Copy static bundle từ stage build
COPY --from=builder /app/dist /usr/share/nginx/html

# Copy cấu hình Nginx SPA routing & reverse proxy
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]

