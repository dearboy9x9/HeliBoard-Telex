// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.viettelex

/**
 * Compact top-frequency Vietnamese syllable table (~1,360 syllables, extracted from vnlexicon.bin)
 * used by [VietTelexSlipFixer] for sub-millisecond candidate ranking and Tier-4 validation without
 * requiring disk I/O.
 */
internal object VietCommonSyllables {
    private const val DATA = """
không:248 tôi:248 có:244 là:244 anh:238 của:236 một:234 và:233 đã:232 được:232 bạn:231 người:230 ta:229 đi:229
sẽ:228 đó:228 cho:227 này:227 cô:225 làm:225 gì:224 thể:224 với:224 em:223 phải:223 rồi:223 ấy:223 chúng:222
trong:222 ở:222 để:221 con:220 nói:220 lại:219 những:219 ra:219 sao:219 đến:219 biết:218 các:218 mà:218 thế:218
đây:218 khi:217 như:217 mình:216 nào:216 nó:216 thì:216 cũng:215 vậy:215 về:215 cậu:214 nhưng:214 đang:214 muốn:213
vào:213 cái:212 ông:212 bị:211 chỉ:211 thấy:211 việc:210 còn:209 cả:209 nhà:209 rất:209 giờ:208 họ:208 nhiều:208
nên:208 sự:208 từ:208 vì:208 điều:208 nếu:207 công:206 hơn:206 ngày:206 thật:206 đâu:206 chuyện:205 cần:205 đầu:205
ai:204 nghĩ:204 tom:204 cảm:203 mẹ:203 năm:203 thành:203 thôi:203 trên:203 học:202 nhất:202 nữa:202 sau:202 đấy:202
cách:201 lên:201 quá:201 tại:201 à:201 chưa:200 hay:200 hãy:200 trước:200 tốt:200 ý:200 ăn:200 đúng:200 cùng:199
khác:199 mọi:199 mới:199 quan:199 theo:199 thích:199 thứ:199 tin:199 yêu:199 chứ:198 hai:198 qua:198 số:198 xin:198
đừng:198 chính:197 nghe:197 sống:197 thời:197 định:197 bao:196 lúc:196 tìm:196 tới:196 vẫn:196 bố:195 chị:195 gia:195
giúp:195 hiện:195 nhân:195 rằng:195 thực:195 tiếng:195 tự:195 xem:195 động:195 bảo:194 cơ:194 nhận:194 nước:194 sinh:194
tiền:194 tình:194 ơn:194 bản:193 bắt:193 chết:193 cuộc:193 hàng:193 nay:193 nhìn:193 bà:192 bằng:192 cứ:192 dụng:192
gặp:192 hiểu:192 lần:192 nhau:192 tớ:192 xe:192 đồng:192 chắc:191 hợp:191 luôn:191 lý:191 mặt:191 nhé:191 tất:191
bộ:190 chơi:190 do:190 gian:190 hình:190 hắn:190 hết:190 tay:190 tâm:190 tên:190 bên:189 gọi:189 kết:189 lắm:189
lời:189 ngay:189 ngoài:189 thông:189 tiếp:189 trở:189 viên:189 bỏ:188 chào:188 cháu:188 hành:188 hỏi:188 lỗi:188 máy:188
mất:188 nhiên:188 tháng:188 thân:188 thường:188 toàn:188 trường:188 vụ:188 đề:188 đều:188 bài:187 bất:187 cao:187 câu:187
hôm:187 phòng:187 đưa:187 đường:187 đại:187 đối:187 dùng:186 giải:186 gái:186 hoặc:186 lấy:186 lớn:186 mày:186 năng:186
phát:186 trọng:186 đánh:186 bé:185 bọn:185 giá:185 hội:185 pháp:185 trung:185 tính:185 tập:185 từng:185 vâng:185 vị:185
đẹp:185 đồ:185 ba:184 chẳng:184 cố:184 giới:184 quả:184 sử:184 thêm:184 thương:184 trời:184 vui:184 báo:183 bình:183
chọn:183 chủ:183 khó:183 mang:183 mua:183 nhanh:183 nhớ:183 nơi:183 phần:183 sáng:183 sĩ:183 vừa:183 điểm:183 điện:183
độ:183 chú:182 cầu:182 dù:182 hoàn:182 liên:182 nam:182 quyết:182 quốc:182 thức:182 trả:182 tuyệt:182 tối:182 vấn:182
ạ:182 ừ:182 bệnh:181 chiến:181 chút:181 loại:181 lẽ:181 mơ:181 ngươi:181 phụ:181 tao:181 thay:181 trai:181 trẻ:181
vô:181 đổi:181 đời:181 ảnh:181 biệt:180 bác:180 chiếc:180 cảnh:180 cửa:180 giết:180 hiệu:180 khỏi:180 kinh:180 kỳ:180
mấy:180 mắt:180 mỗi:180 nghĩa:180 ngủ:180 nhỏ:180 nữ:180 sách:180 sản:180 trình:180 tài:180 tưởng:180 tạo:180 xuất:180
xuống:180 đủ:180 bây:179 bởi:179 cấp:179 dễ:179 giống:179 hả:179 hệ:179 lòng:179 sát:179 sức:179 tiên:179 vẻ:179
đáng:179 an:178 chúa:178 chỗ:178 cuối:178 cá:178 cứu:178 dân:178 giữ:178 gần:178 khiến:178 khách:178 lo:178 lâu:178
lượng:178 lực:178 mạnh:178 rõ:178 thiết:178 tuổi:178 tác:178 tư:178 viết:178 vật:178 đình:178 đất:178 đội:178 ơi:178
ổn:178 chất:177 dịch:177 kẻ:177 nghiệp:177 ngài:177 nhật:177 quay:177 sợ:177 trang:177 tử:177 uống:177 vài:177 đơn:177
đặt:177 cha:176 chuyển:176 hoa:176 kế:176 minh:176 thần:176 thủ:176 tiêu:176 tế:176 xác:176 đàn:176 đợi:176 biến:175
chạy:175 chịu:175 chờ:175 chứng:175 dưới:175 giao:175 kia:175 kể:175 mở:175 nhỉ:175 phẩm:175 quân:175 tham:175 thị:175
tra:175 trí:175 văn:175 xảy:175 ít:175 đau:175 đặc:175 chân:174 dẫn:174 giáo:174 hóa:174 liệu:174 mặc:174 phương:174
sở:174 thuốc:174 thư:174 thử:174 trị:174 việt:174 xa:174 đứa:174 diễn:173 dự:173 kiểm:173 luật:173 mai:173 màu:173
ngồi:173 nổi:173 quyền:173 thanh:173 thống:173 trái:173 trưởng:173 vệ:173 vọng:173 vợ:173 xong:173 đôi:173 đọc:173 a:172
bay:172 bán:172 chuẩn:172 chồng:172 chức:172 hôn:172 hướng:172 lập:172 phục:172 thuật:172 tinh:172 tiến:172 tục:172 đêm:172
đứng:172 bàn:171 bóng:171 chia:171 chắn:171 càng:171 cây:171 giả:171 hồ:171 khoảng:171 khỏe:171 kiếm:171 nằm:171 nội:171
sai:171 sư:171 thu:171 thắng:171 thằng:171 tiết:171 trò:171 trông:171 tuần:171 tương:171 ôi:171 đấu:171 địa:171 buổi:170
bước:170 chi:170 chí:170 cười:170 dài:170 giữa:170 gây:170 hơi:170 khá:170 lưu:170 lịch:170 nguyên:170 phía:170 quy:170
quên:170 sắp:170 thoại:170 tranh:170 tăng:170 tượng:170 án:170 ứng:170 ban:169 chúc:169 cổ:169 da:169 hoàng:169 hoạt:169
khu:169 khả:169 lợi:169 may:169 mong:169 mục:169 mỹ:169 nghiệm:169 phố:169 sớm:169 thi:169 thuộc:169 thú:169 thưa:169
tích:169 tội:169 viện:169 áo:169 đông:169 chế:168 danh:168 dành:168 dừng:168 hạ:168 hạnh:168 hồi:168 khí:168 kiến:168
nhiêu:168 phim:168 phân:168 phép:168 quý:168 thiên:168 tuy:168 tổ:168 xử:168 yên:168 âm:168 chó:167 cung:167 căn:167
cực:167 giấc:167 ký:167 lạc:167 mạng:167 nghỉ:167 nhiệm:167 phúc:167 phút:167 phạm:167 sẵn:167 thái:167 triển:167 trợ:167
tàu:167 tức:167 đá:167 độc:167 chung:166 coi:166 duy:166 giác:166 giảm:166 gửi:166 hữu:166 món:166 mừng:166 ngon:166
nhập:166 phá:166 sang:166 to:166 ty:166 tổng:166 vi:166 vũ:166 xã:166 xấu:166 đạo:166 đầy:166 buồn:165 bánh:165
chuyên:165 doanh:165 giỏi:165 hiểm:165 hạn:165 hộ:165 kiểu:165 kỹ:165 lớp:165 lựa:165 mức:165 nhạc:165 phí:165 phản:165
quen:165 riêng:165 suy:165 thất:165 thầy:165 tiểu:165 truyền:165 tỉnh:165 y:165 yếu:165 biển:164 bữa:164 chăm:164 cáo:164
cạnh:164 cập:164 diện:164 du:164 hòa:164 lạ:164 mời:164 nhờ:164 phong:164 thiếu:164 triệu:164 tránh:164 trận:164 tệ:164
vời:164 đức:164 ư:164 bắn:163 ca:163 di:163 dậy:163 gắng:163 hát:163 hưởng:163 khăn:163 kiện:163 máu:163 mưa:163
mật:163 nghệ:163 ngôi:163 quản:163 rời:163 tim:163 tây:163 áp:163 điên:163 đóng:163 ồ:163 bức:162 cuốn:162 hoạch:162
hy:162 hại:162 linh:162 lạnh:162 lắng:162 ma:162 mãi:162 mùa:162 mối:162 ngoại:162 ngu:162 ngờ:162 ngữ:162 phù:162
quanh:162 quần:162 sàng:162 sắc:162 thúc:162 vàng:162 vòng:162 đô:162 đảm:162 bí:161 chàng:161 chấp:161 cà:161 cũ:161
cộng:161 cụ:161 ghi:161 ghét:161 khoa:161 khóa:161 khốn:161 nguy:161 nha:161 nóng:161 tai:161 thận:161 tiệt:161 trách:161
trực:161 vực:161 xúc:161 ích:161 ô:161 đoán:161 đăng:161 biểu:160 chống:160 cám:160 cẩn:160 dạy:160 hẹn:160 khoản:160
kim:160 kéo:160 la:160 lá:160 lệ:160 mau:160 mái:160 mẫu:160 nạn:160 rượu:160 suốt:160 sẻ:160 the:160 trạng:160
tóc:160 tĩnh:160 tạm:160 vùng:160 xây:160 đa:160 đỡ:160 ước:160 chiều:159 châu:159 chương:159 cánh:159 dung:159 dương:159
dấu:159 dối:159 dựng:159 giản:159 hà:159 hút:159 hậu:159 hẳn:159 kìa:159 luyện:159 ly:159 lái:159 nguồn:159 nhóm:159
nàng:159 phủ:159 so:159 sâu:159 thẳng:159 tiện:159 truy:159 trắng:159 tín:159 tấn:159 tận:159 tố:159 đám:159 đạt:159
cược:158 già:158 giấy:158 hề:158 hứa:158 khóc:158 luận:158 lễ:158 mã:158 nghị:158 phi:158 quái:158 rộng:158 sơ:158
sửa:158 thuyết:158 thịt:158 toán:158 trải:158 tòa:158 vận:158 đen:158 đoạn:158 đỏ:158 chữ:157 cân:157 cầm:157 cắt:157
dàng:157 dạng:157 dục:157 giận:157 gồm:157 khai:157 kích:157 lai:157 mắn:157 nghi:157 nhảy:157 nhắc:157 phê:157 ràng:157
rơi:157 rối:157 súng:157 thiện:157 thoát:157 tỷ:157 vương:157 vượt:157 xanh:157 xét:157 ánh:157 đem:157 đoàn:157 ấn:157
băng:156 bại:156 bắc:156 chả:156 cưới:156 dòng:156 giám:156 gã:156 hầu:156 im:156 lệnh:156 mắc:156 ngốc:156 nhẹ:156
nuôi:156 nặng:156 nửa:156 sân:156 sóc:156 thuận:156 thậm:156 thừa:156 đảo:156 bè:155 bầu:155 bận:155 chuyến:155 dám:155
dây:155 dữ:155 e:155 hỗ:155 kì:155 kỷ:155 lao:155 lộ:155 mười:155 mệt:155 nghiêm:155 ngăn:155 nỗi:155 sạch:155
thăm:155 trừ:155 tôn:155 vua:155 ví:155 đuổi:155 đùa:155 đổ:155 buộc:154 chà:154 chữa:154 dụ:154 gà:154 hồng:154
hủy:154 khám:154 khắc:154 kính:154 lan:154 lửa:154 miệng:154 muộn:154 môi:154 môn:154 ngôn:154 nấu:154 quán:154 thủy:154
tiếc:154 tiệc:154 trốn:154 tướng:154 tặng:154 vai:154 đáp:154 đèn:154 bốn:153 cơn:153 cải:153 gốc:153 hài:153 hải:153
khẩu:153 loài:153 lương:153 lầm:153 mèo:153 nghiên:153 ngân:153 phiền:153 quà:153 siêu:153 sữa:153 thẩm:153 tù:153 tùy:153
tầm:153 xuyên:153 á:153 bạc:152 chóng:152 cư:152 cử:152 gió:152 in:152 khoan:152 khổ:152 lành:152 lão:152 màn:152
mê:152 mùi:152 nhiệt:152 nhắn:152 niềm:152 núi:152 nắm:152 rút:152 soát:152 sếp:152 thai:152 thua:152 thuê:152 thù:152
thơ:152 thượng:152 thả:152 trữ:152 tô:152 tải:152 vốn:152 xếp:152 đào:152 đích:152 đột:152 biên:151 bật:151 chụp:151
dưỡng:151 dần:151 hấp:151 hồn:151 khởi:151 khủng:151 lô:151 lũ:151 miễn:151 nền:151 phổ:151 răng:151 rửa:151 thưởng:151
vết:151 xinh:151 xung:151 đón:151 ưu:151 bơi:150 chim:150 dõi:150 dạ:150 giàu:150 huy:150 huynh:150 hộp:150 làng:150
lãnh:150 lặng:150 lối:150 lừa:150 nghề:150 nâng:150 nổ:150 sổ:150 thoải:150 thỏa:150 thở:150 trần:150 túi:150 tầng:150
tắm:150 tắt:150 tỏ:150 tụi:150 đói:150 đẩy:150 đốc:150 ấm:150 binh:149 bếp:149 bụng:149 chán:149 dựa:149 hương:149
hảo:149 hỏng:149 hứng:149 lưng:149 ngược:149 ngắn:149 nhóc:149 niệm:149 nối:149 sáu:149 sông:149 sơn:149 thấp:149 tấm:149
tốc:149 tồn:149 ác:149 chiếu:148 chậm:148 chỉnh:148 chừng:148 cơm:148 cặp:148 dầu:148 hàn:148 hào:148 hùng:148 hổ:148
i:148 khắp:148 kiếp:148 kèo:148 lĩnh:148 mô:148 mũi:148 ngành:148 ngừng:148 phiên:148 phóng:148 quyển:148 tha:148 thiệu:148
thuyền:148 thảo:148 trùng:148 trăm:148 trộm:148 trụ:148 tắc:148 tổn:148 vỡ:148 đài:148 đằng:148 bảng:147 bổ:147 chảy:147
cờ:147 dĩ:147 giấu:147 giọng:147 hi:147 hạt:147 họp:147 khuyên:147 khảo:147 kịp:147 long:147 loạn:147 nguyễn:147 ngại:147
nhẫn:147 nợ:147 phạt:147 phận:147 quảng:147 quỷ:147 say:147 sóng:147 trà:147 trì:147 tuyến:147 tường:147 tộc:147 tờ:147
vẽ:147 đương:147 ẩn:147 bảy:146 cháy:146 chạm:146 chối:146 chứa:146 cục:146 dọn:146 ghế:146 giây:146 giường:146 mẽ:146
mềm:146 ngạc:146 ngọt:146 nè:146 rừng:146 song:146 tan:146 thao:146 thánh:146 trưa:146 trấn:146 tịch:146 chặt:145 cướp:145
diệt:145 dị:145 giày:145 góp:145 họa:145 liền:145 mộng:145 nga:145 nguyện:145 ngựa:145 nhu:145 niên:145 sa:145 thẻ:145
trao:145 trại:145 tuyển:145 táo:145 túc:145 tươi:145 tạp:145 tả:145 xuân:145 âu:145 ôm:145 bày:144 bò:144 căng:144
cứng:144 dạo:144 giai:144 góc:144 gấp:144 hiệp:144 hò:144 hỏa:144 lí:144 lính:144 lục:144 miền:144 mạch:144 mộ:144
ngọc:144 não:144 rắc:144 sung:144 suất:144 săn:144 uy:144 xưa:144 đeo:144 đòi:144 đế:144 cam:143 che:143 chiếm:143
cưng:143 giành:143 khỉ:143 kém:143 lẫn:143 lỗ:143 mệnh:143 mỏi:143 nhầm:143 nhằm:143 ninh:143 nông:143 phán:143 phó:143
rau:143 san:143 thang:143 thờ:143 tuyết:143 tàn:143 tá:143 tái:143 tán:143 tân:143 điển:143 đập:143 đậu:143 đệ:143
địch:143 chín:142 cãi:142 cận:142 dao:142 dáng:142 giang:142 hè:142 khô:142 kiên:142 kêu:142 lâm:142 lê:142 lỡ:142
mát:142 mươi:142 ngã:142 nhiễm:142 nắng:142 quang:142 quê:142 rẻ:142 sạn:142 thiệt:142 thách:142 trứng:142 tí:142 tồi:142
u:142 xóa:142 xương:142 ép:142 điềm:142 bang:141 bia:141 bãi:141 can:141 chuột:141 chặn:141 cường:141 cản:141 cấm:141
cấu:141 dính:141 dường:141 dọa:141 gương:141 gắn:141 ha:141 huấn:141 hạng:141 kem:141 kê:141 kịch:141 lát:141 lãng:141
mì:141 mượn:141 ngàn:141 ném:141 sàn:141 sứ:141 trống:141 tủ:141 vé:141 vườn:141 vội:141 xu:141 xứng:141 đạn:141
đạp:141 đỉnh:141 đựng:141 bào:140 bút:140 chu:140 chìa:140 cổng:140 ga:140 ghê:140 hoang:140 huyện:140 hối:140 khiển:140
kiệm:140 lông:140 lượt:140 ngang:140 ngoan:140 ngơi:140 nương:140 pha:140 phú:140 phối:140 phức:140 sót:140 thụ:140 trúng:140
tuyên:140 tốn:140 vân:140 vững:140 ám:140 đồn:140 ủy:140 tuệ:130 dược:129 tứ:129 cự:124 thự:114 quế:107 huế:105
mướn:85 quẻ:80 lòe:70 nhòe:65 dứ:20
"""

    val frequencies: Map<String, Int> by lazy {
        val map = HashMap<String, Int>(2048)
        var start = 0
        val len = DATA.length
        while (start < len) {
            while (start < len && DATA[start] <= ' ') start++
            if (start >= len) break
            var end = start
            while (end < len && DATA[end] > ' ') end++
            val colon = DATA.indexOf(':', start)
            if (colon in (start + 1) until end) {
                val word = DATA.substring(start, colon)
                val freq = DATA.substring(colon + 1, end).toIntOrNull() ?: 0
                map[word] = freq
            }
            start = end
        }
        map
    }

    fun frequency(wordLower: String): Int = frequencies[wordLower] ?: 0

    fun isCommon(wordLower: String): Boolean = frequencies.containsKey(wordLower)
}
