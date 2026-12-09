# Lumi Player

Ứng dụng xem video và nghe nhạc cho Android, viết bằng Kotlin, Jetpack Compose và Media3 (ExoPlayer).

## Cách chạy

1. Cài **Android Studio** (bản Koala 2024.1 trở lên) và mở thư mục `LumiPlayer`.
2. Chờ Gradle đồng bộ (lần đầu cần Internet để tải thư viện, Android Studio sẽ tự tải Gradle 8.7).
3. Cắm điện thoại (bật Gỡ lỗi USB) hoặc dùng máy ảo, bấm **Run**.
4. Để có file `.apk` cài tay: menu **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

Yêu cầu: Android 8.0 (API 26) trở lên.

## Build APK trên GitHub (không cần cài Android Studio)

1. Tạo repository mới trên GitHub, rồi đẩy toàn bộ nội dung thư mục `LumiPlayer` lên nhánh `main`
   (hoặc kéo thả các file lên trang repository bằng nút **Add file → Upload files**).
   Nhớ giữ thư mục ẩn `.github`.
2. Mở tab **Actions**. Workflow **Build APK** sẽ tự chạy sau mỗi lần đẩy mã. Có thể chạy tay bằng
   **Run workflow**.
3. Chạy xong (khoảng 5 đến 10 phút lần đầu), mở lần chạy đó và tải **LumiPlayer-debug-apk** ở mục
   Artifacts. Giải nén ra file `.apk` rồi cài lên điện thoại (cho phép cài từ nguồn không xác định).
   APK debug đã ký bằng khóa debug nên cài được ngay.
   APK debug dùng khóa cố định `app/debug.keystore` (không bí mật), nên các bản build về sau cài đè
   lên nhau được mà không mất dữ liệu. Nếu máy đang có bản debug build trước khi có file này,
   hãy gỡ bản cũ một lần rồi mới cài.
4. Nếu build lỗi, mở bước màu đỏ trong lần chạy để xem lỗi, hoặc tải artifact `build-reports`.

**Cài bản mới = cập nhật app (không mất dữ liệu)**: Android coi APK mới là bản cập nhật khi
cùng tên gói (`com.lumi.player`), cùng khóa ký và mã phiên bản lớn hơn. Dự án đã lo cả ba điều đó:
khóa debug cố định `app/debug.keystore`, và mã phiên bản tự tăng theo số lần chạy workflow
(`100 + số lần chạy`, tên phiên bản dạng `1.1.<số lần chạy>`). Mở Cài đặt trong app để xem phiên bản đang cài.
Lưu ý: luôn chọn **một loại APK** và dùng mãi. APK debug và APK release ký bằng hai khóa khác nhau nên
không cài đè lên nhau được. Danh sách yêu thích, playlist, lịch sử và cài đặt được giữ nguyên khi cập nhật.

**APK release có ký riêng (tùy chọn)**: tạo keystore một lần trên máy bất kỳ có Java:

```
keytool -genkeypair -v -keystore release.jks -alias lumi -keyalg RSA -keysize 2048 -validity 10000
base64 -w 0 release.jks
```

Rồi vào repository **Settings → Secrets and variables → Actions** và thêm 4 secret:
`KEYSTORE_BASE64` (chuỗi base64 ở trên), `KEYSTORE_PASSWORD`, `KEY_ALIAS` (ví dụ `lumi`), `KEY_PASSWORD`.
Từ đó mỗi lần build sẽ có thêm artifact **LumiPlayer-release-apk**. Hãy tự giữ file `release.jks`
cẩn thận: mất nó thì không cập nhật được app đã cài.

Đẩy một tag dạng `v1.0` (`git tag v1.0 && git push origin v1.0`) sẽ tự tạo bản **Release** kèm file APK.

## Tính năng

**Video**
- Phát MP4, MKV, MOV, AVI, WebM, 3GP, MPEG-TS, MPEG-PS, FLV, OGV, HLS (.m3u8), DASH, và link http/https.
- Cử chỉ: chạm đúp trái/phải tua 10 giây, vuốt dọc bên trái chỉnh độ sáng, bên phải chỉnh âm lượng, vuốt ngang để tua, giữ ngón tay để tua nhanh 2x.
- **Video 4K**: phát 4K (và 8K nếu máy giải mã được) bằng bộ giải mã phần cứng của điện thoại; HDR10, Dolby Vision hiển thị đúng màu trên màn hình HDR. Nhãn 4K/2K hiện cạnh tên video và trong danh sách. Phát trực tuyến không bị giới hạn theo độ phân giải màn hình; mở "Âm thanh và phụ đề" để xem thông tin luồng (độ phân giải, codec, fps) và chọn chất lượng thủ công. Nếu máy không giải mã nổi, app báo rõ lý do. Khi thu phóng, hình ảnh tạm chuyển sang TextureView nên HDR có thể kém chính xác hơn trong lúc zoom.
- **Thu phóng**: chụm hoặc mở hai ngón để thu nhỏ/phóng to video (50% đến 500%, zoom quanh điểm giữa hai ngón), kéo bằng hai ngón khi đã phóng to. Có nút chữ hiển thị mức phóng ở hàng công cụ, chạm để đổi nhanh 100%, 150%, 200%, 300%. Mức phóng tự về 100% khi sang video khác.
- Tốc độ phát 0.25x đến 3x, chọn luồng âm thanh, bật/tắt phụ đề, nạp phụ đề ngoài (SRT, VTT, ASS/SSA, TTML).
- Khóa màn hình điều khiển, đổi tỉ lệ (vừa khung / cắt đầy / kéo giãn), xoay màn hình, lặp video.
- Hình trong hình (PiP), tự nhớ vị trí xem dở, mục "Xem tiếp" ở trang chủ.
- Mở video trực tiếp từ trình quản lý tệp hoặc trình duyệt ("Mở bằng Lumi Player").

**Nhạc**
- Thư viện theo Bài hát, Album, Nghệ sĩ, Playlist, Yêu thích; tìm kiếm.
- Phát nền với thông báo, điều khiển trên màn hình khóa, nút tai nghe/Bluetooth.
- Hàng đợi (phát tiếp theo, thêm vào hàng đợi, xóa), ngẫu nhiên, lặp, hẹn giờ tắt nhạc.
- Playlist tự tạo, yêu thích, lịch sử nghe, mini player.

**Tính năng thêm**
- **Equalizer**: băng tần theo thiết bị, preset có sẵn, tăng bass, âm thanh vòm. Dùng chung cho nhạc và video. Mở từ màn hình Đang phát, từ trình phát video hoặc từ Cài đặt. Cần phát một bài hoặc video trước để equalizer sẵn sàng.
- **Tải phụ đề tự động**: trong trình phát video, mở "Âm thanh và phụ đề" rồi chọn "Tìm và tải phụ đề tự động". Dùng dịch vụ SubDL, cần API key miễn phí (đăng ký tại subdl.com, dán key vào app một lần). Tự đổi bảng mã cũ về UTF-8.
- **Widget**: nhấn giữ màn hình chính, chọn Widget, thêm "Lumi Player". Hiện bìa, tên bài, nút trước, phát/tạm dừng, sau.

**Giao diện**
- Material 3, màu động theo hình nền (Android 12+), chế độ sáng/tối.

## Giới hạn đã biết

- **AVI** dùng bộ đọc AVI của Media3 (thử nghiệm): phát tốt video H.264, MPEG-4 (DivX/Xvid), MJPEG. Âm thanh AC3/DTS trong AVI có thể không có tiếng vì Android không giải mã sẵn; muốn có thì cần thêm bộ giải mã FFmpeg.
- Một số codec (HEVC, AV1, AC3/DTS) tùy phần cứng điện thoại.
- Phần tải phụ đề dựa vào cấu trúc phản hồi của SubDL mà mình chưa kiểm thử được; nếu không ra kết quả, hãy báo lại để chỉnh.
- Dự án được viết mà chưa được biên dịch thử trên máy thật hoặc Android Studio, nên lần đầu build có thể cần sửa vài lỗi nhỏ.

## Cấu trúc

```
app/src/main/java/com/lumi/player/
  MainActivity.kt, VideoPlayerActivity.kt, MediaViewModel.kt, LumiApp.kt
  data/      MediaStore, lưu yêu thích/playlist/lịch sử/cài đặt
  playback/  PlaybackService (nhạc nền), MusicController
  ui/        Trang chủ, Video, Nhạc, Đang phát, Mini player, Cài đặt, trình phát video
```
