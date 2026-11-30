# FINVERSE — AI-Powered Personal Finance Assistant

Ứng dụng quản lý tài chính cá nhân thông minh với backend Spring Boot (`com.finverse`), PostgreSQL và frontend React + TypeScript + Vite.

## Cấu trúc dự án

```text
Finverse/
├── backend/                 # Spring Boot 3.4 (Java 17) REST API
├── frontend/                # React 19 + TypeScript + Vite + Tailwind CSS
├── docker-compose.yml       # PostgreSQL 16 + Backend + Frontend (Nginx)
└── .env.example             # Mẫu biến môi trường
```

## Khởi chạy nhanh với Docker Compose

1. Tạo tệp `.env` từ `.env.example` và cấu hình các biến môi trường (`DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `GEMINI_API_KEY`, ...).
2. Chạy toàn bộ hệ thống:

```bash
docker compose up --build
```
