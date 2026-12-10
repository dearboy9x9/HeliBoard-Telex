# ⌨️ iOS Key VN

<p align="center">
  <strong>Bàn phím Tiếng Việt phong cách iOS cho Android — Miễn phí, không quảng cáo, mã nguồn mở.</strong>
</p>

<p align="center">
  <a href="https://github.com/dearboy9x9/HeliBoard-Telex/releases/latest">
    <img src="https://img.shields.io/badge/Download-T%E1%BA%A3i%20b%E1%BA%A3n%20m%E1%BB%9Bi%20nh%E1%BA%A5t%20(APK)-007AFF?style=for-the-badge&logo=android&logoColor=white" alt="Tải iOS Key VN mới nhất">
  </a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/License-GPLv3-blue.svg" alt="License: GPL v3">
  <img src="https://img.shields.io/badge/Package-com.kien.ioskeyboard-informational.svg" alt="Package">
  <img src="https://img.shields.io/badge/Sound%20Pack-Leobog%20HI8SE-purple.svg" alt="Leobog HI8SE">
  <img src="https://img.shields.io/badge/Architecture-arm64--v8a-success.svg" alt="arm64-v8a">
</p>

<p align="center">
  <img src="docs/images/telex-typing.png" alt="Gõ tiếng Việt Telex trên iOS Key VN" width="45%">
  &nbsp;
  <img src="docs/images/telex-settings.png" alt="Cài đặt bộ gõ tiếng Việt Telex" width="30%">
</p>

---

## 🌟 Giới thiệu

**iOS Key VN** là phiên bản tùy biến chuyên sâu cho người dùng Việt Nam phát triển trên nền mã nguồn mở **[HeliBoard-Telex](https://github.com/dearboy9x9/HeliBoard-Telex)** (kế thừa từ [HeliBoard](https://github.com/Helium314/HeliBoard) và lõi gõ [VietTelex](https://github.com/ptrinh/viettelex)). Ứng dụng mang đến giao diện **iOS Light / iOS Dark** thanh lịch, trải nghiệm gõ Telex chuẩn UniKey thông minh cùng loạt công cụ tăng tốc nhập liệu thực chiến ngay trên bàn phím.

---

## ✨ Bảng tính năng nổi bật (v1.3.0)

| Nhóm tính năng | Mô tả chi tiết |
|---|---|
| **🇻🇳 Telex chuẩn UniKey + Vá trượt phím 4 tầng** | Bỏ dấu tự do, đặt dấu kiểu mới/cũ, tự bảo vệ từ tiếng Anh & từ viết tắt chat (`ko`, `đc`, `stk`, `clb`, `150k`...). Tự động sửa trượt phím ngoại tuyến 4 tầng (<2ms/từ): gộp ký tự lặp (`ttrường → trường`, `đượcc → được`), bỏ `w` thừa (`vieetws → viết`, `bietws → biết`), đảo phím lệch nhịp (`kôhng → không`, `ngưiof → người`, `tinegs → tiếng`, `mouns → muốn`), xóa ký tự quệt cạnh (`khônhg → không`, `cpos → có`) và thay phím lân cận (`tuej → tự`, `suej → sự`, `nuer → nữ`, `ngyoiwf → người`). |
| **↩️ Hoàn tác 1 phím Backspace & Tự học từ bỏ qua** | Chạm **Backspace** ngay sau khi từ vừa tự sửa để khôi phục ngay lập tức về từ gốc (kiểu iOS). Khi bạn hoàn tác cùng 1 từ **từ 2 lần trở lên**, bàn phím tự học và lưu vào **Danh sách trắng cá nhân** để không tự sửa từ đó nữa (xem/xóa dễ dàng trong *Cài đặt → Từ đã học không tự sửa*). |
| **✨ AI Sửa chính tả & Ngữ cảnh cả câu (Hybrid)** | Nút **✨ AI Sửa chính tả** ghim sẵn trên thanh công cụ (hoặc tùy chọn **bấm Space 2 lần**). Kết nối **Gemini AI** sửa sạch chính tả, lỗi trượt Telex, dấu câu và ngữ cảnh cả câu mà giữ nguyên 100% ý gốc & cách xưng hô thân mật, kèm nút **↩️ Hoàn tác** 6 giây. Khi **mất mạng hoặc chưa nhập API Key**, tự động chuyển sang **Sửa nhanh ngoại tuyến (⚡)** dựa trên lõi 4 tầng. |
| **🧮 Tính nhẩm nhanh trực tiếp sau dấu `=`** | Gõ biểu thức toán học ngay trong ô chat rồi bấm `=` để tính tức thì (VD: `150k*4=600.000`, `2tr-350k=1.650.000`, `1.200.000*10%=120.000`), hỗ trợ `k`, `tr`, `%`, dấu chấm hàng nghìn, phẩy thập phân và tính nối tiếp. |
| **🌐 Thanh Dịch 6 chiều Việt ⇄ Anh ⇄ Trung** | Tích hợp trực tiếp trên bàn phím, hỗ trợ dịch qua lại **Việt / Anh / Trung** và nút **Dịch Clipboard** để chèn hoặc thay thế nhanh đoạn văn đang soạn. |
| **🔊 Âm thanh phím cơ thật `Leobog HI8SE`** | 2 chế độ âm thanh tinh gọn: **Leobog HI8SE** (cắt từ bản thu phím cơ thật với 4 biến thể phím chữ xoay vòng ngẫu nhiên + âm riêng cho Space, Backspace, Enter) và **Êm đồng bộ theo phím chữ** (loại bỏ tiếng tạch tạch chói tai). |
| **🎨 Giao diện iOS & Tiện ích đầy đủ** | Giao diện **iOS Light** / **iOS Dark**, nhập liệu bằng giọng nói, lịch sử Clipboard (có ghim), từ điển cá nhân gõ tắt, vuốt phím Space di chuyển con trỏ, và **Sao lưu / Khôi phục** toàn bộ cài đặt chỉ với 1 chạm. |

---

## 🚀 Hướng dẫn cài đặt & kích hoạt (3 bước)

### 1. Tải & cài đặt ứng dụng
- Bấm nút tải trên cùng hoặc truy cập trang **[Releases mới nhất](https://github.com/dearboy9x9/HeliBoard-Telex/releases/latest)** và tải tệp **`iOS-Key-VN-v...-arm64-v8a.apk`**.
- Cài đặt trực tiếp (nếu nâng cấp từ bản cũ, cài đè giữ nguyên toàn bộ cài đặt và từ đã học).
- Mở **Cài đặt Android → Ngôn ngữ & phương thức nhập** (hoặc **Quản lý chung → Danh sách bàn phím**), bật **iOS Key VN** và đặt làm bàn phím mặc định.

### 2. Bật nút Micro (Nhập liệu giọng nói)
- Vào **Cài đặt hệ thống → Quản lý chung → Danh sách bàn phím và mặc định**, bật **Nhập bằng giọng nói của Google** (*Google Voice Typing*).
- Chạm biểu tượng **Micro** trên thanh công cụ bàn phím để nhập liệu giọng nói tiếng Việt.

### 3. Kích hoạt Gemini AI Sửa chính tả miễn phí (30 giây)
> *Mẹo: Không cần API Key bạn vẫn có thể bấm nút **✨** để chạy chế độ **Sửa nhanh ngoại tuyến (⚡)**.*

1. Lấy API Key miễn phí tại **[https://aistudio.google.com/apikey](https://aistudio.google.com/apikey)** (đăng nhập Google → **Create API key**).
2. Mở app **iOS Key VN → AI Sửa chính tả → Gemini API Key** và dán khóa của bạn vào (khóa chỉ lưu cục bộ trên máy, không bao giờ gửi đi đâu ngoài máy chủ Gemini).
3. Bấm **Kiểm tra kết nối API** để xác nhận kết nối thành công.

---

## 📜 Mã nguồn mở & Giấy phép

Dự án **iOS Key VN** được tùy biến từ mã nguồn mở **[HeliBoard-Telex](https://github.com/dearboy9x9/HeliBoard-Telex)**, phát triển trên nền **[HeliBoard](https://github.com/Helium314/HeliBoard)** và bộ lõi gõ **[VietTelex](https://github.com/ptrinh/viettelex)** theo giấy phép **GNU General Public License v3.0 (GPL-3.0)**.

- Chi tiết kỹ thuật bộ gõ Telex: [`docs/VIETNAMESE_TELEX.md`](docs/VIETNAMESE_TELEX.md)
- Ghi chú phát hành chuẩn: [`RELEASE_NOTES.md`](RELEASE_NOTES.md)
