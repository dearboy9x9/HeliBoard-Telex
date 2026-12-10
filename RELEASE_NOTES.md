# ⌨️ iOS Key VN — Bàn phím Tiếng Việt phong cách iPhone cho Android

**iOS Key VN** là bàn phím Android miễn phí, không quảng cáo, mã nguồn mở tùy biến từ [HeliBoard-Telex](https://github.com/dearboy9x9/HeliBoard-Telex), kết hợp giao diện tinh tế kiểu iOS cùng bộ gõ Tiếng Việt Telex thông minh, âm thanh phím cơ thật **Leobog HI8SE**, công cụ tính nhẩm, dịch thuật 6 chiều và AI sửa chính tả cả câu.

---

## ✨ Tính năng nổi bật (đến v1.3.0)

| Nhóm tính năng | Chi tiết |
|---|---|
| **🇻🇳 Telex chuẩn UniKey + Vá trượt phím 4 tầng** | Bỏ dấu tự do, đặt dấu kiểu mới/cũ, tự bảo vệ từ tiếng Anh & từ viết tắt chat (`ko`, `đc`, `stk`, `clb`, `150k`...). Tự động sửa trượt phím ngoại tuyến 4 tầng cực nhanh (<2ms/từ: `kôhng → không`, `ngưiof → người`, `tinegs → tiếng`, `mouns → muốn`, `ttrường → trường`, `đượcc → được`, `vieetws → viết`, `tuej → tự`, `cpos → có`). |
| **↩️ Hoàn tác 1 phím Backspace & Tự học từ bỏ qua** | Bấm **Backspace** ngay sau khi từ vừa tự sửa để lập tức khôi phục lại đúng từ gốc kiểu iOS. Nếu hoàn tác cùng một từ **từ 2 lần trở lên**, bàn phím tự ghi nhớ vào **Danh sách trắng cá nhân** để không bao giờ tự sửa từ đó nữa (có mục quản lý & xóa trong Cài đặt). |
| **✨ AI Sửa chính tả & Ngữ cảnh cả câu (Hybrid)** | Nút **✨ AI Sửa chính tả** ghim sẵn trên thanh công cụ (hoặc tùy chọn **bấm Space 2 lần**). Dùng **Gemini AI** sửa sạch chính tả, dấu câu và ngữ cảnh cả câu mà vẫn giữ nguyên giọng điệu tự nhiên, kèm nút **↩️ Hoàn tác** trong 6 giây. Khi **mất mạng hoặc chưa nhập API Key**, bàn phím tự động chuyển sang **Sửa nhanh ngoại tuyến (⚡)** không làm gián đoạn thao tác. |
| **🧮 Tính nhẩm trực tiếp sau dấu `=`** | Gõ phép tính bất kỳ ngay trong ô chat rồi bấm `=` để ra kết quả tức thì (VD: `150k*4=600.000`, `2tr-350k=1.650.000`, `1.200.000*10%=120.000`), hỗ trợ `k`, `tr`, `%`, dấu chấm hàng nghìn, phẩy thập phân và tính nối tiếp. |
| **🌐 Dịch trực tiếp 6 chiều Việt ⇄ Anh ⇄ Trung** | Thanh **Dịch** tích hợp ngay trên bàn phím, hỗ trợ dịch nhanh 6 chiều **Việt / Anh / Trung** và nút **Dịch Clipboard** 1 chạm để thay thế hoặc chèn thẳng vào ô nhập liệu. |
| **🔊 Âm thanh phím cơ thật `Leobog HI8SE`** | Cắt trực tiếp từ bộ âm phím cơ thật **Leobog HI8SE** (4 biến thể phím chữ xoay vòng ngẫu nhiên + âm riêng cho Space, Backspace, Enter) cho cảm giác gõ trầm ấm, sống động; đi kèm chế độ **Êm đồng bộ theo phím chữ** không còn tiếng tạch tạch khó chịu. |
| **🎨 Giao diện iOS Sáng / Tối & Tiện ích toàn diện** | Giao diện **iOS Light / iOS Dark** sắc nét, nhập liệu giọng nói, lịch sử Clipboard có ghim, từ điển cá nhân gõ tắt, vuốt phím Space di chuyển con trỏ mượt mà, và **Sao lưu / Khôi phục** toàn bộ cài đặt + từ đã học chỉ với 1 chạm. |

---

## 🚀 Hướng dẫn cài đặt & kích hoạt nhanh (3 bước)

### Bước 1: Tải và cài đặt APK
1. Tải tệp **`iOS-Key-VN-v...-arm64-v8a.apk`** ở phần **Assets** bên dưới (tương thích hầu hết điện thoại Android hiện nay).
2. Mở tệp `.apk` để cài đặt. Nếu đang dùng phiên bản cũ hơn, bạn chỉ cần **cài đè trực tiếp** — toàn bộ cài đặt, từ điển gõ tắt và danh sách từ đã học đều được giữ nguyên 100%.
3. Vào **Cài đặt hệ thống → Ngôn ngữ & bàn phím** (hoặc **Quản lý chung → Danh sách bàn phím**), bật **iOS Key VN** và chọn làm bàn phím mặc định.

### Bước 2: Bật nút Micro (Nhập liệu giọng nói)
1. Trong **Cài đặt hệ thống → Quản lý chung → Danh sách bàn phím và mặc định**, đảm bảo đã bật **Nhập bằng giọng nói của Google** (*Google Voice Typing*).
2. Từ đó, chỉ cần chạm biểu tượng **Micro** trên thanh công cụ bàn phím để đọc tiếng Việt thành văn bản tức thì.

### Bước 3: Lấy Gemini API Key miễn phí (30 giây) cho AI Sửa chính tả sâu
> *Không bắt buộc: nếu chưa nhập Key, nút **✨** vẫn hoạt động ở chế độ **Sửa nhanh ngoại tuyến (⚡)**.*

1. Truy cập **[https://aistudio.google.com/apikey](https://aistudio.google.com/apikey)** bằng tài khoản Google và bấm **Create API key** (hoàn toàn miễn phí).
2. Mở ứng dụng **iOS Key VN → AI Sửa chính tả → Gemini API Key**, dán khóa vừa tạo vào và lưu lại.
3. Bấm **Kiểm tra kết nối API** ngay bên dưới để xác nhận khóa hoạt động ổn định.
