# Hướng dẫn đóng góp & Quy trình Git (CH Academy)

## 1. Chiến lược nhánh (Git Branching Model)

- **`main`**: Nhánh sản phẩm ổn định (Production-ready). Chỉ nhận Pull Request từ `develop` hoặc `hotfix/*` khi toàn bộ CI đều xanh.
- **`develop`**: Nhánh tích hợp chính cho các tính năng đang phát triển.
- **`feat/<ten-tinh-nang>`**: Nhánh phát triển tính năng mới (tạo từ `develop`).
- **`fix/<ten-loi>`**: Nhánh sửa lỗi (tạo từ `develop`, hoặc từ `main` với `hotfix/*`).
- **`chore/<cong-viec>`**: Nâng cấp cấu hình, CI, tối ưu dọn dẹp repo.
- **`docs/<tai-lieu>`**: Cập nhật tài liệu.

## 2. Quy ước Commit (Conventional Commits)

Sử dụng tiền tố chuẩn:
- `feat(scope): ...` — Tính năng mới
- `fix(scope): ...` — Sửa lỗi
- `refactor(scope): ...` — Tối ưu code không đổi hành vi
- `security(scope): ...` — Vá/siết bảo mật
- `docs(scope): ...` — Tài liệu
- `chore(scope): ...` — Hạ tầng, build, dọn dẹp

## 3. Kiểm tra trước khi tạo Pull Request

- **Backend:** `cd backend && .\mvnw.cmd test -Dtest="!*IntegrationTest"` (hoặc full test khi có PostgreSQL).
- **Frontend:** `cd frontend && npm run test -- --run && npm run build`.
- **Bảo mật:** Không commit `.env`, API key, secret, log tạm, `node_modules/`, `target/`.
