## Mô tả thay đổi
<!-- Tóm tắt ngắn gọn bạn đã thêm/sửa gì và tại sao -->

## Loại thay đổi
- [ ] `feat`: Tính năng mới
- [ ] `fix`: Sửa lỗi
- [ ] `refactor`: Tối ưu code
- [ ] `security`: Nâng cấp bảo mật
- [ ] `docs` / `chore`: Tài liệu / Hạ tầng

## Kiểm tra (Checklist)
- [ ] Backend unit tests pass (`./mvnw test -Dtest="!*IntegrationTest"`)
- [ ] Frontend tests & build pass (`npm run test -- --run && npm run build`)
- [ ] Không chứa secret, `.env`, hoặc file rác/log
- [ ] Nếu có thay đổi DB, đã tạo Flyway migration tuần tự (`Vxx__...sql`)
