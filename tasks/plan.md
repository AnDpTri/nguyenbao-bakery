# Kế hoạch: Việc 1, ba trang chủ để chọn

Nguồn: `SPEC.md`, `spec/SPEC-web-khach.md`, `spec/SPEC-bo-3d.md`. Các việc sau chỉ lập kế hoạch khi An đã chọn kiểu.

## Quyết định kỹ thuật

- **Ảnh dựng nền trong suốt**, bóng đổ nằm trong kênh trong suốt. Một bộ hình đặt được lên mọi màu nền, không lộ mép.
- **Dựng sẵn và 3D trực tiếp dùng chung một file ánh sáng** (`bo-3d/studio.ts`), nên đổi tầng không giật màu. Lúc khách kéo thì vẽ nhanh, dừng tay thì cộng dồn ánh sáng cho tới khi giống ảnh dựng rồi ngừng vẽ.
- Trang chủ đọc dữ liệu tĩnh trong một file. Nối Firestore ở việc 2.

## Rủi ro

| Rủi ro | Cách chặn |
|---|---|
| Bộ khung nặng quá mức | Đo ngay sau khi dựng, giảm số khung trước khi giảm chất lượng |
| Máy ít RAM | Dựng từng bánh, không chạy cùng máy ảo |
