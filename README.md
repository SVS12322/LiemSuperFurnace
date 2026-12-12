# LiemSuperFurnace

Lò nung siêu tốc theo world cho Paper 1.20.4 – 1.21.x. Ngoài danh sách world, lò chạy vanilla hoàn toàn.

## Y?u c?u

- Paper/Purpur 1.20.4 - 1.21.x
- Java 21


## C?i ??t

1. T?i `LiemSuperFurnace-1.0.0.jar` t? m?c **Releases** (ho?c build ? d??i).
2. B? v?o th? m?c `plugins/`.
3. Kh?i ??ng l?i server.
4. Ch?nh `plugins/LiemSuperFurnace/config.yml` n?u c?n r?i `/reload confirm`.

## Tính năng

**Giới hạn theo world & loại lò**
- Chỉ áp dụng trong `worlds: [...]` của `config.yml`.
- Bật/tắt từng loại trong `furnace-types`: `FURNACE`, `BLAST_FURNACE`, `SMOKER`.

**Tốc độ nấu**
- `cook-speed-multiplier` (mặc định 20×) — ghi vào `cookSpeedMultiplier` của lò qua Paper API, lưu trong NBT (`Paper.CookSpeedMultiplier`), không bị vanilla reset.
- `minimum-cook-ticks` chặn cận dưới — tránh multiplier quá lớn làm cookTime về 0.
- Output và XP do vanilla tính → **không thể dupe** dù lấy ra nhanh.

**Nhiên liệu vô tận**
- `infinite-fuel: true` — lò luôn có fuel hiển thị (`fuel-display-item`), `FurnaceBurnEvent` set `setConsumeFuel(false)` + `setBurnTime` để không tiêu hao.
- `burn-refresh-ticks` (20 = 1s) làm mới burnTime định kỳ để thanh lửa luôn đầy.

**Bảo vệ**
- Không đập (`prevent-break`), không nổ (`prevent-explosion`, cả TNT/Creeper/bed), không piston đẩy/kéo (`prevent-piston`).
- Khóa slot fuel (`prevent-fuel-take`): chặn click trực tiếp, shift-click từ input, number key, offhand swap, double-click, drag.
- Chặn hopper rút nhiên liệu (`prevent-fuel-hopper`).
- Vẫn cho bỏ input và lấy result bình thường.

## Lệnh & quyền

| Lệnh | Quyền |
|---|---|
| `/lsf reload` | `liemsuperfurnace.admin` |
| `/lsf info` (kiểm tra world hiện tại) | `liemsuperfurnace.admin` |

`liemsuperfurnace.bypass` — đập lò / thao tác fuel khi bảo trì.

## Cấu hình chính

```yaml
worlds: [smelt_world, resource_farm]
furnace-types:
  FURNACE: true
  BLAST_FURNACE: true
  SMOKER: true
cook-speed-multiplier: 20.0
minimum-cook-ticks: 2
infinite-fuel: true
fuel-display-item: BLAZE_ROD
burn-refresh-ticks: 20
burn-duration-ticks: 200
protection:
  prevent-break: true
  prevent-explosion: true
  prevent-piston: true
  prevent-fuel-take: true
  prevent-fuel-hopper: true
```

## Build

```bat
build-jar.bat
```
Jar → `build/LiemSuperFurnace-1.0.0.jar`. Hoặc `mvn package`.

## Ghi chú kỹ thuật — đọc trước khi sửa

**Không quét chunk.** `FurnaceManager` giữ tập lò đã biết (thêm khi mở GUI / bắt đầu nung / đặt lò), refresh mỗi `burn-refresh-ticks` (mặc định 20 tick). Không có vòng lặp quét block entity mỗi tick.

**Tại sao `setCookSpeedMultiplier` chứ không tự cộng `cookTime`.** Decompile `AbstractFurnaceBlockEntity.serverTick` của Paper 1.21.4:
- `cookingTotalTime = getTotalCookTime(..., cookSpeedMultiplier)` gọi lại mỗi mẻ hoàn thành và khi bắt đầu nêm.
- `cookSpeedMultiplier` serialize vào NBT.

Nên multiplier là đòn bền vững; tự cộng `cookTime` song song với vanilla sẽ gây double-speed và rối loạn XP.

**An toàn với GUI đang mở.** `Furnace.update()` ghi đè block entity từ snapshot — nếu lò đang có người xem, update định kỳ có thể làm mất item vừa đặt. Vì vậy `refreshTracked` **không gọi update()** khi `getViewers()` không rỗng; chỉ set burnTime trên snapshot, để vanilla tự giữ trạng thái mở.

**Slot layout** (chuẩn 3 slot): `0` input, `1` fuel, `2` result. Listener chặn theo raw slot và theo hành động (xem `FurnaceInventoryListener`).
