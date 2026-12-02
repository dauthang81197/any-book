# any-book

Thư viện sách PDF cá nhân: đăng nhập Google, import/đọc PDF, dịch đoạn bôi đen sang tiếng Việt, theo dõi tiến độ đọc.

## Chuẩn bị
1. **Google OAuth**: Google Cloud Console → Credentials → OAuth client (Web). Thêm redirect URI
   `http://localhost:5173/login/oauth2/code/google`. Lấy client id/secret.
2. **Cloudflare R2**: tạo bucket (private) + API token (Object Read & Write). Đặt **CORS** cho bucket:
   ```json
   [{"AllowedOrigins":["http://localhost:5173"],"AllowedMethods":["GET","PUT"],"AllowedHeaders":["*"],"MaxAgeSeconds":3000}]
   ```
3. Copy `.env.example`, điền giá trị, rồi `export` các biến đó (hoặc `set -a; source .env; set +a`).

## Chạy
```bash
cd backend  && mvn spring-boot:run     # http://localhost:8080
cd frontend && pnpm install && pnpm dev # http://localhost:5173  (mở địa chỉ này)
```

## Quy tắc
- Chỉ các email trong `ALLOWED_EMAILS` được đăng nhập.
- Sách ở trạng thái **Đang đọc** không xóa được (API trả 409). Bấm "Đã xong" để mở khóa việc xóa.
- Trình duyệt chỉ nhận signed URL ngắn hạn của R2; bucket luôn private.
- Dịch: mặc định MyMemory (miễn phí, giới hạn quota); đặt `GOOGLE_TRANSLATE_API_KEY` để dùng Google Translate.
