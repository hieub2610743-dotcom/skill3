# Rift VFX Coin Wall — Fabric 1.20.1 (v2.2.0, GitHub Actions Build Ready)

Repo đã cấu hình sẵn để **đẩy thẳng lên GitHub** và tự động build file `.jar` bằng GitHub Actions (không cần `gradlew` hay `gradle-wrapper.jar`).

## Nâng cấp ở bản v2.2.0 (Bức tường xu)
- **Hệ thống thác xu riêng 1 draw-call (`RiftVfxRenderer.java`):** thay thế 44 đồng xu GeckoLib cũ bằng bức tường xu đặc kín render trực tiếp qua `RenderLayer.getEntityCutout(...)` (có depth-sorting chuẩn, nhẹ FPS).
- **Mật độ tường xu:** ~`3.700` xu đang rơi (`1.800` xu/giây) + tối đa `700` xu nảy & rải trên mặt đất, độ phủ mặt trước **`78–86%`** đều từ `Y = 25` xuống tận mặt đất thật.
- **Vận tốc giới hạn đều:** `10–14` block/s giúp bức tường không bị kéo dãn thưa dần ở gần đất.
- **Bám sát vết nứt thật:** tự đọc vị trí & trạng thái mở/đóng trực tiếp từ `rift_seg_01..16` (đã sửa `animation.rift.spawn` sang `"loop": false` để chuyển mượt sang `idle`).
- **4 loại xu gốc từ `rift_vfx.png`:** vàng (`50%`), bạc (`18%`), đồng (`18%`), ngọc xanh lam (`14%`), kích thước `0.50–0.72` block, đầy đủ 2 mặt trước/sau.
- **Thời lượng:** mở `0.96s` → đổ tường xu liên tục (`9.0s` tổng thời gian mở) → khép `0.80s` và chờ `2.6s` cho đợt xu cuối rơi & nảy hết rồi tự xóa entity.

## Cách build trên GitHub
1. Giải nén file ZIP này.
2. Tạo/cập nhật repo GitHub và upload **toàn bộ nội dung bên trong thư mục vừa giải nén** (đảm bảo `.github/workflows/build.yml`, `build.gradle`, `gradle.properties`, `settings.gradle`, `src/` nằm ngay ở thư mục gốc của repo).
3. Vào tab **Actions** → chọn workflow **Build Fabric Mod** (nếu chưa tự chạy thì bấm **Run workflow**).
4. Build xong, mở lượt chạy xanh → mục **Artifacts** → tải **`riftvfx-fabric-1.20.1`**.
5. Giải nén lấy file **`riftvfx-2.2.0.jar`** (bỏ file `-sources.jar`).

## Cách cài & dùng trong Minecraft
- Cài **Minecraft Java 1.20.1** + **Fabric Loader** + **Fabric API (1.20.1)** + **GeckoLib 4 (1.20.1 Fabric)**.
- Chép `riftvfx-2.2.0.jar` vào thư mục `mods/`.
- Trong game (quyền OP / bật cheat):
  - `/riftvfx spawn` — tạo vết nứt cao 25 block, dài 20 block đổ bức tường xu.
  - `/riftvfx spawn ~ ~ ~4` — tạo ở tọa độ chỉ định.
  - `/riftvfx close` — đóng tất cả vết nứt trong bán kính 128 block.

## Tùy chỉnh nhanh trong `src/main/java/com/example/riftvfx/client/RiftVfxRenderer.java`
- **Đặc kín gần như 100%:** tăng `WALL_SPAWN_RATE = 2100.0f`, `MAX_FALLING_COINS = 4500`, `COIN_SIZE_MIN = 0.58f`, `COIN_SIZE_MAX = 0.80f`.
- **Tường mảnh hơn khi nhìn ngang:** giảm `WALL_THICKNESS` từ `0.55f` xuống `0.25f`.
- **Nhẹ cho máy yếu:** giảm `WALL_SPAWN_RATE = 1100.0f`, `MAX_FALLING_COINS = 2400`.
