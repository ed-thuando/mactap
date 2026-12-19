# MacTap

Điều khiển âm lượng và nhạc (phát/dừng, bài trước/sau) trên Mac từ điện thoại Android, qua Tailscale.
Dùng được với mọi app phát nhạc: Spotify, Music, YouTube trên trình duyệt...

## Cài nhanh (2 bước)
1. **Điện thoại:** mở link sau và cài APK (cho phép cài từ nguồn không xác định):
   https://github.com/ed-thuando/mactap/releases/latest/download/MacTap.apk
2. **Mac:** dán lệnh này vào Terminal:
   ```sh
   git clone https://github.com/ed-thuando/mactap.git ~/mactap && ~/mactap/server/install.sh && ~/mactap/server/pair.sh
   ```
   Lệnh sẽ mở trang Accessibility: bật `mediakey`. Sau đó quét mã QR bằng camera điện thoại.
   Nếu điện thoại đang cắm cáp adb, app tự được cài và kết nối luôn, không cần bước 1.

Chi tiết từng bước ở dưới.

## Cần có
- Mac và điện thoại cùng đăng nhập một tài khoản Tailscale, và đang bật Tailscale.
- Trên Mac: Xcode Command Line Tools (`xcode-select --install`).

## Cài trên Mac (một lần)
```sh
git clone https://github.com/ed-thuando/mactap.git ~/mactap && cd ~/mactap
./server/install.sh
```
(Hoặc tải `mactap.zip` ở mục [Releases](https://github.com/ed-thuando/mactap/releases), giải nén và chạy lệnh như trên.)
- Server tự chạy mỗi khi đăng nhập, trên cổng 8799. Server chỉ nhận lệnh từ máy trong Tailscale và phải có token.
- System Settings sẽ mở trang **Accessibility**: bật `mediakey` (nếu chưa có trong danh sách thì bấm **+** và chọn `build/mediakey`).
  Nếu thiếu quyền này, nút Phát/Dừng/Bài trước/Bài sau sẽ không chạy. Âm lượng vẫn chạy bình thường.

## Kết nối điện thoại
```sh
./server/pair.sh
```
- **Điện thoại đang cắm cáp (adb):** script tự cài app MacTap và điền sẵn địa chỉ và token. Không phải gõ gì.
  APK lấy từ `dist/MacTap.apk`, nếu không có thì tự tải từ Releases.
- **Không cắm cáp:** script hiện một mã QR. Cài [MacTap.apk](https://github.com/ed-thuando/mactap/releases/latest/download/MacTap.apk) lên điện thoại trước, rồi quét QR bằng camera.
  Sau khi quét xong thì xoá file `/tmp/mac-remote-pair.png`, vì trong đó có token.
- Muốn nhập tay thì chạm vào tiêu đề "MacTap" trong app.

## Dùng
- Màn hình chính có nút Phát/Dừng, bài trước, bài sau, thanh âm lượng và nút +/−. Chạm vào số % để tắt hoặc bật tiếng.
- Khi app đang mở, phím âm lượng của điện thoại sẽ chỉnh âm lượng Mac.
- **Bubble:** bật công tắc "Bubble điều khiển nổi". Lần đầu, app sẽ xin quyền hiển thị trên app khác.
  Chạm vào bubble để mở bảng điều khiển, kéo để di chuyển. Kéo bubble xuống nút ✕ ở giữa cạnh dưới màn hình để ẩn nó.
- Nút Phát/Dừng tự cập nhật theo việc Mac có đang phát ra âm thanh hay không. Âm báo hoặc cuộc gọi cũng được tính là "đang phát".

## Xử lý sự cố
- Log của server: `/tmp/mac-remote.log`
- Kiểm tra quyền: `build/mediakey check` trả `ok` là đã có quyền.
- Tắt server: `launchctl bootout gui/$(id -u)/com.local.mac-remote`
- App báo "Mất kết nối": kiểm tra Tailscale đã bật trên cả Mac và điện thoại chưa.

## Build lại (dành cho người phát triển)
```sh
./dist.sh          # build APK rồi đóng gói dist/mactap.zip để mang sang máy khác
```
Cần JDK 21 và Android SDK.
