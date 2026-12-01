<div align="center">

# MeGo – Multi-Vendor Hotel Booking Platform

**Nền tảng Đặt phòng Khách sạn & Khu nghỉ dưỡng Đa đối tác tích hợp Trợ lý ảo AI RAG**

🌐 **Live Demo:** [https://mego-hotel-booking-pla.vercel.app/](https://mego-hotel-booking-pla.vercel.app/) · 📚 **Kho Tài liệu Kỹ thuật:** [`documents/README.md`](documents/README.md)

![Java 21](https://img.shields.io/badge/Java_21-ED8B00?style=flat&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_4.1.1_%2F_4.0.9-6DB33F?style=flat&logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring_Cloud_2025.1.4-6DB33F?style=flat&logo=spring&logoColor=white)
![Spring Modulith](https://img.shields.io/badge/Spring_Modulith_2.1.1-6DB33F?style=flat&logo=spring&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring_AI_2.0.2-6DB33F?style=flat&logo=spring&logoColor=white)
![React 19](https://img.shields.io/badge/React_19-20232A?style=flat&logo=react&logoColor=61DAFB)
![TypeScript](https://img.shields.io/badge/TypeScript_6-3178C6?style=flat&logo=typescript&logoColor=white)
![MariaDB](https://img.shields.io/badge/MariaDB_11.7-003545?style=flat&logo=mariadb&logoColor=white)
![PostgreSQL pgvector](https://img.shields.io/badge/PostgreSQL_16_pgvector-4169E1?style=flat&logo=postgresql&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB_7.0-47A248?style=flat&logo=mongodb&logoColor=white)
![Redis](https://img.shields.io/badge/Redis_7-DC382D?style=flat&logo=redis&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ_3.13-FF6600?style=flat&logo=rabbitmq&logoColor=white)

*Find your stay. Make your journey better.*

<br/>

<img src="documents/image-review-project/guest/01-trang-chu-khach-san.png" alt="Trang chủ nền tảng đặt phòng khách sạn MeGo" width="100%" />

</div>

---

## Mục lục

1. [Giới thiệu & Tính năng cốt lõi theo 4 phân hệ](#1-giới-thiệu--tính-năng-cốt-lõi-theo-4-phân-hệ)
2. [Trải nghiệm Giao diện Hệ thống (71 Màn hình Thực tế)](#2-trải-nghiệm-giao-diện-hệ-thống-71-màn-hình-thực-tế)
3. [Kiến trúc Microservices & Luồng Dữ liệu](#3-kiến-trúc-microservices--luồng-dữ-liệu)
4. [Công nghệ & Kỹ thuật Trọng tâm](#4-công-nghệ--kỹ-thuật-trọng-tâm)
5. [Hợp đồng API, Định tuyến Gateway & Sự kiện RabbitMQ](#5-hợp-đồng-api-định-tuyến-gateway--sự-kiện-rabbitmq)
6. [Hướng dẫn Khởi chạy Nhanh (1 Lệnh Docker Compose)](#6-hướng-dẫn-khởi-chạy-nhanh-1-lệnh-docker-compose)
7. [Cấu trúc Thư mục Dự án](#7-cấu-trúc-thư-mục-dự-án)
8. [Đội ngũ Thực hiện & Thông tin Học thuật](#8-đội-ngũ-thực-hiện--thông-tin-học-thuật)

---

## 1. Giới thiệu & Tính năng cốt lõi theo 4 phân hệ

**MeGo** là sàn giao dịch đặt phòng khách sạn và khu nghỉ dưỡng trực tuyến đa đối tác (**Multi-Vendor B2B2C Booking Platform**), kết nối trực tiếp du khách với các chủ cơ sở lưu trú trên toàn quốc. Dự án tiến hóa qua 3 chặng kiến trúc thực tế (**Layered Monolith** → **Spring Modulith 12 Modules** → **Microservices Hybrid**), phục vụ trọn vẹn **4 phân hệ người dùng**:

| Phân hệ | Tính năng nổi bật |
| :--- | :--- |
| **1. Khách vãng lai (`Guest`)** | • Khám phá điểm đến nổi bật, bộ lọc đa tiêu chí (khoảng giá, hạng sao, điểm đánh giá, tiện nghi, chính sách).<br>• **Tìm kiếm ngữ nghĩa thông minh MeGo AI** (`pgvector` 768 chiều) & tư vấn phòng theo ngôn ngữ tự nhiên.<br>• Xem chi tiết khách sạn, thư viện ảnh, hạng phòng, bản đồ tương tác Leaflet, đánh giá thực tế.<br>• Đăng ký tài khoản xác thực **OTP qua Email**, đăng nhập 2 bước, hỗ trợ song ngữ Việt – Anh (`i18n`). |
| **2. Khách hàng (`Customer`)** | • **Giữ chỗ phòng tạm thời 10 phút trên Redis** ngay khi bấm chọn phòng chống tranh chấp (*Overbooking*).<br>• Đặt phòng cho bản thân hoặc đặt hộ người thân, áp dụng Voucher khuyến mãi & tích/đổi điểm hạng thẻ **MeGo Club**.<br>• **Đặt phòng trực tiếp ngay trong khung Chat AI (`ChatBookingWizard` 3 bước)** + quét mã **VietQR** tự động xác nhận.<br>• Quản lý lịch sử đặt chỗ, vé nhận phòng điện tử QR, hủy đơn & nhận hoàn tiền, lưu danh sách yêu thích (`Wishlist`). |
| **3. Đối tác (`Partner`)** | • Nộp hồ sơ pháp lý đăng ký cơ sở lưu trú (Onboarding), quản lý danh sách khách sạn, hạng phòng & **Sơ đồ phòng trực quan**.<br>• Thiết lập lịch giá linh hoạt và đóng/mở tồn kho phòng theo từng ngày (`RoomInventory`).<br>• Tiếp nhận & xử lý đơn đặt phòng, hủy/No-Show, tự tạo mã khuyến mãi riêng cho cơ sở lưu trú.<br>• Theo dõi báo cáo doanh thu, sổ cái dòng tiền, đối soát rút tiền (`Payout`), phân quyền nhân viên, gửi Ticket hỗ trợ & **Trợ lý AI vận hành riêng cho Đối tác**. |
| **4. Quản trị viên (`Admin`)** | • Dashboard giám sát GMV toàn sàn, doanh thu hoa hồng, xu hướng tăng trưởng và xuất báo cáo chuẩn `.xlsx`.<br>• Thẩm định & phê duyệt hồ sơ pháp lý đối tác mới, quản lý toàn bộ khách sạn và tài khoản người dùng.<br>• Quản lý chiến dịch khuyến mãi toàn sàn, cấu hình tỷ lệ hoa hồng, xử lý hàng đợi **Hoàn tiền cho khách**.<br>• Kiểm duyệt đánh giá vi phạm, tra cứu **Nhật ký kiểm toán hệ thống (`Audit Log`)**, thống kê hành vi (`Tracking`) & **Trợ lý AI điều hành toàn sàn**. |

---

## 2. Trải nghiệm Giao diện Hệ thống (71 Màn hình Thực tế)

### 🌟 Điểm nhấn Giao diện Toàn cảnh

<table>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/02-dien-thong-tin-dat-phong.png" alt="Giữ chỗ phòng 10 phút và điền thông tin đặt phòng" width="100%" /><br/>
      <sub><b>Luồng Đặt phòng & Giữ chỗ Redis 10 phút + Áp dụng Voucher</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/03-thanh-toan-chuyen-khoan-vietqr.png" alt="Thanh toán quét mã VietQR tự động kiểm tra giao dịch" width="100%" /><br/>
      <sub><b>Thanh toán Chuyển khoản VietQR Tự động Kiểm tra Giao dịch</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/01-dashboard-tong-quan-partner.png" alt="Partner Portal Dashboard" width="100%" /><br/>
      <sub><b>Cổng Đối tác Khách sạn (Partner Operations Portal)</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/01-dashboard-tong-quan-he-thong.png" alt="Admin Center Dashboard" width="100%" /><br/>
      <sub><b>Trung tâm Quản trị Toàn sàn (Central Admin System)</b></sub>
    </td>
  </tr>
</table>

<p align="center"><b>🤖 Trợ lý ảo MeGo AI 2.0 (Anti-Hallucination RAG) & Đặt phòng 3 bước ngay trên khung Chat</b></p>

<table>
  <tr>
    <td width="33%" align="center">
      <img src="documents/image-review-project/guest/07-tim-kiem-va-tu-van-ai.png" alt="Tư vấn phòng Đà Lạt bằng AI RAG" width="100%" /><br/>
      <sub><b>1. Tư vấn dữ liệu thật từ MariaDB</b></sub>
    </td>
    <td width="33%" align="center">
      <img src="documents/image-review-project/customer/13-ai-chat-dat-phong-buoc-1-ngay.png" alt="Đặt phòng từng bước ngay trên khung Chat" width="100%" /><br/>
      <sub><b>2. Wizard đặt phòng trực tiếp trên Chat</b></sub>
    </td>
    <td width="33%" align="center">
      <img src="documents/image-review-project/customer/16-ai-chat-quet-ma-vietqr.png" alt="Quét VietQR ngay trong khung Chat" width="100%" /><br/>
      <sub><b>3. Quét mã VietQR & Xác nhận tự động</b></sub>
    </td>
  </tr>
</table>

---

### 📂 Bộ Sưu tập Đầy đủ 71 Màn hình theo Từng Phân hệ *(Nhấn để mở rộng)*

<details>
<summary><b>🧭 Phân hệ 1: Khách vãng lai – Khám phá, Tìm kiếm AI, Chi tiết Khách sạn & Xác thực OTP (23 màn hình)</b></summary>
<br/>

<table>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/01-trang-chu-khach-san.png" width="100%" /><br/>
      <sub><b>01. Trang chủ nền tảng đặt phòng MeGo</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/02-diem-den-hang-dau.png" width="100%" /><br/>
      <sub><b>02. Các điểm đến du lịch hàng đầu</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/03-khach-san-noi-bat.png" width="100%" /><br/>
      <sub><b>03. Danh sách khách sạn & khu nghỉ dưỡng nổi bật</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/04-tim-kiem-khach-san.png" width="100%" /><br/>
      <sub><b>04. Thanh tìm kiếm theo điểm đến, ngày lưu trú & số khách</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/05-ket-qua-tim-kiem.png" width="100%" /><br/>
      <sub><b>05. Trang danh sách kết quả tìm kiếm khách sạn</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/06-loc-danh-sach-khach-san.png" width="100%" /><br/>
      <sub><b>06. Bộ lọc chuyên sâu (khoảng giá, sao, đánh giá, tiện ích)</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/08-xem-chi-tiet-khach-san.png" width="100%" /><br/>
      <sub><b>07. Trang chi tiết khách sạn</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/09-thu-vien-anh-khach-san.png" width="100%" /><br/>
      <sub><b>08. Xem chi tiết bộ sưu tập ảnh thực tế</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/10-tong-quan-khach-san.png" width="100%" /><br/>
      <sub><b>09. Giới thiệu tổng quan cơ sở lưu trú</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/11-tien-nghi-khach-san.png" width="100%" /><br/>
      <sub><b>10. Danh mục tiện nghi & dịch vụ nổi bật</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/12-danh-sach-loai-phong.png" width="100%" /><br/>
      <sub><b>11. Bảng hạng phòng, sức chứa & tồn kho thực tế</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/13-chi-tiet-phong-tieu-chuan.png" width="100%" /><br/>
      <sub><b>12. Thông tin chi tiết hạng phòng Tiêu chuẩn</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/14-chi-tiet-phong-king-size.png" width="100%" /><br/>
      <sub><b>13. Thông tin chi tiết hạng phòng giường King size</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/15-chinh-sach-luu-tru.png" width="100%" /><br/>
      <sub><b>14. Chính sách nhận/trả phòng, trẻ em & hoàn hủy</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/16-danh-gia-khach-hang.png" width="100%" /><br/>
      <sub><b>15. Điểm xếp hạng & nhận xét thực tế từ khách lưu trú</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/17-ban-do-vi-tri.png" width="100%" /><br/>
      <sub><b>16. Bản đồ tương tác vị trí khách sạn (Leaflet)</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/18-trang-xem-chi-tiet-phong.png" width="100%" /><br/>
      <sub><b>17. Trang riêng xem chi tiết từng hạng phòng & tính giá theo đêm</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/19-dang-ky-tai-khoan.png" width="100%" /><br/>
      <sub><b>18. Màn hình đăng ký tài khoản thành viên mới</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/20-xac-thuc-ma-otp.png" width="100%" /><br/>
      <sub><b>19. Nhập mã xác thực OTP 6 số</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/21-email-ma-otp-gmail.png" width="100%" /><br/>
      <sub><b>20. Email mã OTP gửi thực tế tới hộp thư Gmail người dùng</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/22-dang-nhap-buoc-1-email.png" width="100%" /><br/>
      <sub><b>21. Đăng nhập Bước 1: Định danh tài khoản Email</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/guest/23-dang-nhap-buoc-2-mat-khau.png" width="100%" /><br/>
      <sub><b>22. Đăng nhập Bước 2: Xác thực mật khẩu</b></sub>
    </td>
  </tr>
  <tr>
    <td colspan="2" align="center">
      <img src="documents/image-review-project/guest/07-tim-kiem-va-tu-van-ai.png" width="38%" /><br/>
      <sub><b>23. Tìm kiếm & Tư vấn khách sạn theo địa danh bằng Trợ lý ảo MeGo AI</b></sub>
    </td>
  </tr>
</table>

</details>

<details>
<summary><b>🛎️ Phân hệ 2: Khách hàng Thành viên – Đặt phòng, VietQR, Hồ sơ MeGo Club & Đặt phòng qua AI Chat (19 màn hình)</b></summary>
<br/>

<table>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/01-xem-chi-tiet-va-chon-phong.png" width="100%" /><br/>
      <sub><b>01. Chọn hạng phòng & kích hoạt giữ chỗ tạm 10 phút trên Redis</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/02-dien-thong-tin-dat-phong.png" width="100%" /><br/>
      <sub><b>02. Điền thông tin người đặt / đặt hộ & áp dụng mã giảm giá</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/03-thanh-toan-chuyen-khoan-vietqr.png" width="100%" /><br/>
      <sub><b>03. Thanh toán chuyển khoản ngân hàng VietQR (đếm ngược giữ phòng)</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/04-xac-nhan-thanh-toan-thanh-cong.png" width="100%" /><br/>
      <sub><b>04. Xác nhận thanh toán & phát hành đơn đặt phòng thành công</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/05-danh-sach-don-dat-phong.png" width="100%" /><br/>
      <sub><b>05. Theo dõi trạng thái đơn đặt phòng vừa tạo</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/18-quan-ly-dat-cho-cua-toi.png" width="100%" /><br/>
      <sub><b>06. Quản lý toàn bộ lịch sử đặt chỗ của tôi</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/19-xem-chi-tiet-don-va-ma-checkin.png" width="100%" /><br/>
      <sub><b>07. Chi tiết đơn đặt phòng, hóa đơn & mã QR Check-in điện tử</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/06-ho-so-ca-nhan.png" width="100%" /><br/>
      <sub><b>08. Quản lý thông tin hồ sơ cá nhân & ảnh đại diện</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/07-danh-sach-yeu-thich-wishlist.png" width="100%" /><br/>
      <sub><b>09. Danh sách khách sạn yêu thích đã lưu (Wishlist)</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/08-diem-thuong-mego-club.png" width="100%" /><br/>
      <sub><b>10. Hạng thẻ hội viên & Lịch sử tích/đổi điểm thưởng MeGo Club</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/09-doi-mat-khau.png" width="100%" /><br/>
      <sub><b>11. Bảo mật tài khoản & Đổi mật khẩu</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/customer/10-thong-bao-doi-mat-khau-thanh-cong.png" width="100%" /><br/>
      <sub><b>12. Xác nhận cập nhật mật khẩu thành công</b></sub>
    </td>
  </tr>
  <tr>
    <td colspan="2" align="center">
      <img src="documents/image-review-project/customer/11-phuong-thuc-thanh-toan-da-luu.png" width="60%" /><br/>
      <sub><b>13. Quản lý phương thức thanh toán cá nhân</b></sub>
    </td>
  </tr>
</table>

<p align="center"><b>Luồng Đặt phòng Nhanh 6 Bước ngay bên trong Khung Trò chuyện AI (`ChatBookingWizard`)</b></p>

<table>
  <tr>
    <td width="33%" align="center">
      <img src="documents/image-review-project/customer/12-ai-chat-goi-y-the-phong.png" width="100%" /><br/>
      <sub><b>14. AI gợi ý thẻ phòng còn trống thực tế</b></sub>
    </td>
    <td width="33%" align="center">
      <img src="documents/image-review-project/customer/13-ai-chat-dat-phong-buoc-1-ngay.png" width="100%" /><br/>
      <sub><b>15. Bước 1: Chọn ngày nhận/trả & số phòng</b></sub>
    </td>
    <td width="33%" align="center">
      <img src="documents/image-review-project/customer/14-ai-chat-dat-phong-buoc-2-khach.png" width="100%" /><br/>
      <sub><b>16. Bước 2: Nhập thông tin khách nhận phòng</b></sub>
    </td>
  </tr>
  <tr>
    <td width="33%" align="center">
      <img src="documents/image-review-project/customer/15-ai-chat-dat-phong-buoc-3-xac-nhan.png" width="100%" /><br/>
      <sub><b>17. Bước 3: Kiểm tra tổng tiền (gồm VAT 10%)</b></sub>
    </td>
    <td width="33%" align="center">
      <img src="documents/image-review-project/customer/16-ai-chat-quet-ma-vietqr.png" width="100%" /><br/>
      <sub><b>18. Quét VietQR & tự động kiểm tra giao dịch</b></sub>
    </td>
    <td width="33%" align="center">
      <img src="documents/image-review-project/customer/17-ai-chat-dat-phong-thanh-cong.png" width="100%" /><br/>
      <sub><b>19. Hoàn tất & nhận thẻ xác nhận ngay trên Chat</b></sub>
    </td>
  </tr>
</table>

</details>

<details>
<summary><b>🏨 Phân hệ 3: Đối tác Chủ Khách sạn – Vận hành Phòng, Tồn kho, Khuyến mãi & Dòng tiền (18 màn hình)</b></summary>
<br/>

<table>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/01-dashboard-tong-quan-partner.png" width="100%" /><br/>
      <sub><b>01. Bảng điều khiển tổng quan vận hành hàng ngày của Đối tác</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/02-thong-tin-khach-san.png" width="100%" /><br/>
      <sub><b>02. Quản lý hồ sơ chi tiết khách sạn, vị trí & tài khoản nhận tiền</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/03-danh-sach-co-so-luu-tru.png" width="100%" /><br/>
      <sub><b>03. Quản lý danh sách nhiều cơ sở lưu trú thuộc chuỗi đối tác</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/04-quan-ly-loai-phong.png" width="100%" /><br/>
      <sub><b>04. Quản lý danh mục hạng phòng & phòng vật lý</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/05-so-do-phong-truc-quan.png" width="100%" /><br/>
      <sub><b>05. Sơ đồ phòng trực quan theo tầng & trạng thái lưu trú</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/06-cau-hinh-gia-phong.png" width="100%" /><br/>
      <sub><b>06. Cấu hình bảng giá phòng linh hoạt</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/07-lich-ton-kho-va-dong-mo-ban.png" width="100%" /><br/>
      <sub><b>07. Lịch tồn kho theo từng ngày & đóng/mở bán phòng</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/08-quan-ly-don-dat-phong.png" width="100%" /><br/>
      <sub><b>08. Quản lý đơn đặt phòng, Check-in & Check-out</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/09-quan-ly-huy-va-no-show.png" width="100%" /><br/>
      <sub><b>09. Quản lý đơn hủy & khách không đến (No-Show)</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/10-khuyen-mai-va-voucher.png" width="100%" /><br/>
      <sub><b>10. Quản lý chương trình khuyến mãi & Voucher của khách sạn</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/11-tao-ma-khuyen-mai-moi.png" width="100%" /><br/>
      <sub><b>11. Biểu mẫu thiết lập mã khuyến mãi mới</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/12-tao-ma-khuyen-mai-thanh-cong.png" width="100%" /><br/>
      <sub><b>12. Tạo và kích hoạt mã khuyến mãi thành công</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/13-bao-cao-doanh-thu.png" width="100%" /><br/>
      <sub><b>13. Biểu đồ & Báo cáo phân tích doanh thu đối tác</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/14-dong-tien-va-rut-tien-payout.png" width="100%" /><br/>
      <sub><b>14. Theo dõi sổ cái dòng tiền đối soát & rút tiền (Payout)</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/15-danh-gia-va-phan-hoi-khach.png" width="100%" /><br/>
      <sub><b>15. Quản lý đánh giá & phản hồi trực tiếp khách hàng</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/16-phan-quyen-nhan-vien.png" width="100%" /><br/>
      <sub><b>16. Quản lý danh sách & phân quyền nhân viên cơ sở</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/17-them-nhan-vien-moi.png" width="100%" /><br/>
      <sub><b>17. Mời và cấp quyền cho nhân viên mới</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/partner/18-trung-tam-ho-tro-ticket.png" width="100%" /><br/>
      <sub><b>18. Trung tâm hỗ trợ đối tác (Support Ticket với Admin)</b></sub>
    </td>
  </tr>
</table>

</details>

<details>
<summary><b>🛡️ Phân hệ 4: Quản trị viên Toàn sàn – Thẩm định Đối tác, Hoa hồng, Hoàn tiền & Audit Log (11 màn hình)</b></summary>
<br/>

<table>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/01-dashboard-tong-quan-he-thong.png" width="100%" /><br/>
      <sub><b>01. Dashboard tổng quan GMV, hoa hồng toàn sàn & xuất báo cáo (.xlsx)</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/02-ho-so-cho-tham-dinh-va-canh-bao.png" width="100%" /><br/>
      <sub><b>02. Hàng đợi thẩm định nhanh & luồng cảnh báo vận hành thời gian thực</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/03-duyet-ho-so-doi-tac.png" width="100%" /><br/>
      <sub><b>03. Thẩm định giấy tờ pháp lý & phê duyệt hồ sơ Đối tác</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/04-quan-ly-khach-san-toan-san.png" width="100%" /><br/>
      <sub><b>04. Quản lý trạng thái hoạt động toàn bộ khách sạn trên sàn</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/05-quan-ly-tai-khoan-nguoi-dung.png" width="100%" /><br/>
      <sub><b>05. Quản lý tài khoản người dùng & phân quyền hệ thống</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/06-chien-dich-khuyen-mai-toan-san.png" width="100%" /><br/>
      <sub><b>06. Quản lý chiến dịch khuyến mãi & Voucher toàn sàn</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/07-chi-tiet-chien-dich-khuyen-mai.png" width="100%" /><br/>
      <sub><b>07. Xem chi tiết thông số & hiệu quả chiến dịch khuyến mãi</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/08-hoa-hong-va-bao-cao-tai-chinh.png" width="100%" /><br/>
      <sub><b>08. Đối soát hoa hồng sàn & báo cáo tài chính</b></sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/09-quan-ly-hoan-tien-cho-khach.png" width="100%" /><br/>
      <sub><b>09. Xử lý yêu cầu hoàn tiền về tài khoản ngân hàng cho khách hủy đơn</b></sub>
    </td>
    <td width="50%" align="center">
      <img src="documents/image-review-project/admin/10-kiem-duyet-danh-gia-vi-pham.png" width="100%" /><br/>
      <sub><b>10. Kiểm duyệt đánh giá khách sạn & xử lý báo cáo vi phạm</b></sub>
    </td>
  </tr>
  <tr>
    <td colspan="2" align="center">
      <img src="documents/image-review-project/admin/11-nhat-ky-kiem-toan-audit-log.png" width="60%" /><br/>
      <sub><b>11. Nhật ký kiểm toán hệ thống (System Audit Logs)</b></sub>
    </td>
  </tr>
</table>

</details>

---

## 3. Kiến trúc Microservices & Luồng Dữ liệu

Hệ thống được triển khai theo mô hình **1 API Gateway + 3 Microservices chuyên biệt + 1 Frontend SPA**, tuân thủ nguyên tắc **Database-per-Service (Polyglot Persistence)**, đồng bộ sự kiện tin cậy qua **Transactional Outbox + RabbitMQ** và bảo vệ giao tiếp nội bộ bằng **Resilience4j**.

```mermaid
flowchart TB
    Browser["Frontend SPA\n(React 19 + TypeScript + Vite + Nginx)\nPort 5173"]

    subgraph PublicZone ["Điểm vào duy nhất (Published Port)"]
        Gateway["api-gateway\n(Spring Cloud Gateway 2025.1.4 - WebFlux)\nPort 8080\n• Verify JWT (HMAC-SHA256) & RBAC\n• Strip spoofed X-User-* headers\n• Block /internal/** (403 Forbidden)\n• Attach X-User-Id, X-User-Role, X-Partner-Id, X-Request-Id"]
    end

    subgraph InternalNet ["Mạng nội bộ Docker (mego_internal_net — Không mở port microservice ra Host)"]
        Core["core-business-service\n(Spring Boot 4.1.1 + Spring Modulith 2.1.1)\nPort 8081 (Internal)\n• 12 Domain Modules (ACID)\n• Transactional Outbox\n• Internal API (/internal/api/**)"]
        AI["ai-service\n(Spring Boot 4.0.9 + Spring AI 2.0.2)\nPort 8082 (Internal)\n• Anti-Hallucination RAG (Customer/Partner/Admin)\n• 4-Chunk SHA-256 + Batch Vector Sync\n• Resilience4j CircuitBreaker/Retry/Timeout"]
        Tracking["tracking-service\n(Spring Boot 4.0.9)\nPort 8083 (Internal)\n• Clickstream Batch Ingestion\n• Popular Hotels & Overview Analytics"]

        MariaDB[("MariaDB 11.7\nmego_hotel_system\n(40+ bảng ACID + outbox_events)")]
        PostgresAI[("PostgreSQL 16 + pgvector\nmego_ai_db\n(vector(768) + HNSW Cosine Index)")]
        Redis[("Redis 7\n• Room Hold 10m (Core)\n• Recent 10 Chat Msgs (AI)\n• Query Vector Cache (AI)")]
        MongoDB[("MongoDB 7.0\nmego_tracking\n(tracking_events + TTL 90d)")]
        RabbitMQ[["RabbitMQ 3.13\nmego.events.exchange\n+ DLQ (mego.ai.dlq,\nmego.tracking.booking.dlq)"]]
    end

    Gemini["Google Gemini API\n(gemini-flash-lite-latest &\ngemini-embedding-001)"]

    Browser <-->|"HTTP /api/**, /uploads/**"| Gateway
    Gateway -->|"/api/chat/**\n/api/hotels/vector-search/**"| AI
    Gateway -->|"/api/tracking/**"| Tracking
    Gateway -->|"/api/** (còn lại)\n/uploads/**"| Core

    Core <-->|"JPA / Pessimistic Lock"| MariaDB
    Core <-->|"hold:room:* (TTL 600s)"| Redis
    Core -->|"OutboxPublisherScheduler\n(HOTEL_CHANGED,\nBOOKING_CONFIRMED,\nCANCEL_BOOKING)"| RabbitMQ

    RabbitMQ -->|"HOTEL_CHANGED"| AI
    RabbitMQ -->|"BOOKING_CONFIRMED,\nCANCEL_BOOKING"| Tracking

    AI <-->|"REST /internal/api/**\n+ X-Internal-Token\n+ X-Request-Id (Resilience4j)"| Core
    AI <-->|"Flyway + pgvector (<=>)"| PostgresAI
    AI <-->|"chat:{role}:* &\nai:embed:query:*"| Redis
    AI <-->|"REST v1beta"| Gemini

    Tracking <-->|"Spring Data MongoDB"| MongoDB
```

---

## 4. Công nghệ & Kỹ thuật Trọng tâm

### 4.1. Bảng Công nghệ Sử dụng (Tech Stack)

| Tầng | Công nghệ & Phiên bản | Vai trò chính trong hệ thống |
| :--- | :--- | :--- |
| **Frontend** | **React `19.2`**, **TypeScript `6`**, **Vite `8`**, **Tailwind CSS `v4`**, **MUI**, **Redux Toolkit**, **React Router `v7`**, **`react-i18next`**, **Leaflet**, **`xlsx-js-style`** | SPA phục vụ 4 phân hệ, bản đồ khách sạn, mã VietQR, xuất báo cáo Excel chuẩn và đa ngôn ngữ Việt – Anh. |
| **API Gateway** | **Java 21**, **Spring Boot `4.0.9`**, **Spring Cloud Gateway `2025.1.4`** (Reactive WebFlux/Netty), **JJWT** | Điểm vào duy nhất non-blocking, xác thực JWT, phân quyền RBAC tại biên, chống giả mạo header, quản lý CORS và gắn `X-Request-Id`. |
| **Core Business** | **Java 21**, **Spring Boot `4.1.1`**, **Spring Modulith `2.1.1`**, Spring Data JPA, Spring Security, Spring AMQP, Spring Mail | Đóng gói **12 Domain Modules** độc lập (`ModularityTests`), đảm bảo giao dịch ACID cho đặt phòng – tồn kho – voucher – dòng tiền và Transactional Outbox. |
| **AI Service** | **Java 21**, **Spring Boot `4.0.9`**, **Spring AI `2.0.2`**, **Google Gemini**, **Flyway**, **Resilience4j `2.3.0`** | Tìm kiếm ngữ nghĩa `pgvector` 768 chiều, RAG chống ảo giác tách theo 3 vai trò (`Customer`, `Partner`, `Admin`) và đặt phòng trực tiếp qua khung chat. |
| **Tracking Service** | **Java 21**, **Spring Boot `4.0.9`**, **Spring Data MongoDB**, **Spring AMQP** | Thu thập sự kiện hành vi người dùng theo lô (batch clickstream) và tính điểm độ hot khách sạn theo thời gian thực. |
| **Polyglot DB & Cache** | **MariaDB `11.7`** · **PostgreSQL `16` (`pgvector`)** · **MongoDB `7.0`** · **Redis `7`** · **RabbitMQ `3.13`** | Tối ưu riêng từng loại tải: quan hệ ACID, tìm kiếm vector HNSW, ghi sự kiện khối lượng lớn và bộ nhớ đệm In-Memory `< 1ms`. |
| **DevOps & Infra** | **Docker Compose** (11 containers), **GitHub Actions CI/CD**, **Nginx**, **Mailpit** | Khởi chạy toàn hệ thống bằng 1 lệnh duy nhất, kiểm soát thứ tự bằng Healthcheck, cô lập mạng nội bộ `mego_internal_net`. |

### 4.2. Ba Bài toán Khai thác Redis 7 trong Dự án
1. **Giữ chỗ phòng tạm thời chống Overbooking (`core-business-service`):** Lưu khóa `hold:room:{roomTypeId}:date:{yyyy-MM-dd}:user:{userId}` (`TTL = 600s`) ngay khi khách bấm chọn phòng; tự động xóa khóa ngay khi đơn đã chốt xuống MariaDB để tránh trừ đúp, hoặc tự hết hạn trả lại phòng nếu khách thoát trang.
2. **Bộ nhớ hội thoại ngắn hạn đa vai trò (`ai-service`):** Kết hợp lưu bền vững trên PostgreSQL với danh sách trượt 10 tin nhắn gần nhất trên Redis List `chat:{role}:{userId|guest}:{conversationId}` (`TTL = 24h`).
3. **Cache Vector câu hỏi tìm kiếm (`ai-service`):** Băm câu hỏi bằng SHA-256 vào khóa `ai:embed:query:{sha256}` (`TTL = 24h`), trả kết quả trong `< 1ms` và tiết kiệm hạn mức gọi Google Gemini API.

---

## 5. Hợp đồng API, Định tuyến Gateway & Sự kiện RabbitMQ

### 5.1. Định tuyến & Phân quyền tại `api-gateway` (`:8080`)

| Đường dẫn Public | Dịch vụ đích nội bộ | Yêu cầu Quyền (RBAC) | Ghi chú xử lý tại Gateway |
| :--- | :--- | :---: | :--- |
| `/api/chat/customer/**`, `/api/chat` | `ai-service:8082` | Khách vãng lai / `CUSTOMER` | Xóa sạch `X-User-*` giả mạo từ client; nếu có JWT hợp lệ sẽ gắn `X-User-Id` |
| `/api/chat/partner/**` | `ai-service:8082` | **`PARTNER`** | Tự động phân giải và đính kèm `X-Partner-Id` để cô lập dữ liệu đối tác |
| `/api/chat/admin/**` | `ai-service:8082` | **`ADMIN`** | Chặn `401/403` ngay tại biên nếu không phải Quản trị viên |
| `/api/chat/book` | `ai-service:8082` | **`CUSTOMER` (Bắt buộc JWT)** | Đặt phòng trực tiếp từ Chatbox dựa trên `X-User-Id` xác thực từ Gateway |
| `/api/hotels/vector-search/**` | `ai-service:8082` | Công khai *(riêng `/sync` chỉ `ADMIN`)* | Tìm kiếm ngữ nghĩa `pgvector` kết hợp lọc địa danh tiếng Việt |
| `/api/tracking/events/**` | `tracking-service:8083` | Công khai (`anonymousId` / JWT) | Ghi nhận sự kiện đơn lẻ hoặc gom lô (batch tối đa 50 sự kiện/lần) |
| `/api/tracking/stats/**` | `tracking-service:8083` | **`ADMIN`** | Thống kê tổng quan hành vi và xếp hạng khách sạn thịnh hành |
| `/api/**` *(còn lại)*, `/uploads/**` | `core-business-service:8081` | Tùy phân hệ | Toàn bộ nghiệp vụ Auth, Hotel, Room, Booking, Payment, Partner, Admin |
| `/internal/**` | **Chặn cứng (`403 Forbidden`)** | — | Tuyệt đối không cho phép bên ngoài gọi vào các API liên dịch vụ |

### 5.2. Giao tiếp Nội bộ & Sự kiện Bất đồng bộ
* **Internal REST API (`ai-service` → `core-business-service`):** Bảo vệ bởi mạng nội bộ + header `X-Internal-Token` (so sánh hằng thời gian) + Resilience4j (`CircuitBreaker`, `Retry`, `TimeLimiter`), gồm: `GET /internal/api/hotels`, `GET /internal/api/hotels/{id}`, `POST /internal/api/hotels/realtime-context`, `POST /internal/api/partners/{partnerId}/chat-context`, `POST /internal/api/admin/chat-context`, `POST /internal/api/bookings/chat-book`.
* **RabbitMQ Events (`mego.events.exchange`):** Xuất phát từ bảng `outbox_events` (MariaDB) gồm `HOTEL_CHANGED` (đồng bộ sang `ai-service` kèm DLQ `mego.ai.dlq` & bảng `processed_events`) và `BOOKING_CONFIRMED` / `CANCEL_BOOKING` (đồng bộ sang `tracking-service` kèm DLQ `mego.tracking.booking.dlq`).

---

## 6. Hướng dẫn Khởi chạy Nhanh (1 Lệnh Docker Compose)

### 6.1. Khởi chạy toàn bộ 11 Containers

```bash
# 1. Tạo file .env từ mẫu (có thể điền thêm GEMINI_API_KEY của bạn vào .env)
cp .env.example .env

# 2. Build và khởi chạy toàn bộ hệ thống Microservices
docker compose -f infrastructure/docker-compose.yml up -d --build
```

Sau khi các container lên trạng thái `healthy`:
* **Giao diện Web (Frontend):** `http://localhost:5173`
* **API Gateway:** `http://localhost:8080`
* **RabbitMQ Management UI:** `http://localhost:15672` (`guest` / `guest`)
* **Mailpit Web UI (Hộp thư OTP local):** `http://localhost:8025`

### 6.2. Tài khoản Mẫu Kiểm thử Nhanh

| Vai trò | Email | Mật khẩu |
| :--- | :--- | :--- |
| **Customer** | `customer@mego.vn` | `Customer@123` |
| **Partner (Đã duyệt)** | `partner@mego.vn` | `Partner@123` |
| **Admin** | `admin@mego.vn` | `Admin@123` |

### 6.3. Chạy Kiểm thử Tự động

```bash
mvn -f core-business-service/pom.xml test
mvn -f api-gateway/pom.xml test
mvn -f ai-service/pom.xml test
mvn -f tracking-service/pom.xml test
```

---

## 7. Cấu trúc Thư mục Dự án

```text
MEGO–Multi-Vendor-Hotel-Booking-Platform/
├── api-gateway/                        # Spring Cloud Gateway WebFlux (:8080)
├── core-business-service/              # Core Business – 12 Modules Spring Modulith (:8081)
├── ai-service/                         # AI Chat, Anti-Hallucination RAG & pgvector (:8082)
├── tracking-service/                   # User Clickstream & Analytics trên MongoDB (:8083)
├── frontend/                           # React 19 + TypeScript + Vite + Tailwind v4 + MUI (:5173)
├── database/                           # Dữ liệu SQL khởi tạo đầy đủ (91 khách sạn toàn quốc)
├── infrastructure/
│   ├── docker-compose.yml              # Điều phối 11 containers (Dev/Local)
│   └── docker-compose.prod.yml         # Cấu hình triển khai Production
├── documents/                          # Kho tài liệu kiến trúc, thuyết trình & hình ảnh dự án
│   ├── README.md                       # Mục lục kho tài liệu kỹ thuật
│   ├── 01-system-architecture/         # Kiến trúc tổng thể, Docker, Outbox RabbitMQ, Bảo mật
│   ├── 02-services-and-database/       # Đặc tả chi tiết từng Microservice & 4 CSDL
│   ├── 03-onboarding-and-development/  # Quickstart, kết nối DB debug & quy trình phát triển
│   ├── 04-presentation-and-defense/    # Tài liệu thuyết trình & hỏi đáp bảo vệ đồ án
│   └── image-review-project/           # Bộ 71 ảnh chụp màn hình 4 phân hệ (guest/customer/partner/admin)
├── .env.example                        # Mẫu biến môi trường hệ thống
└── README.md                           # Tài liệu giới thiệu chính của dự án
```

---

## 8. Đội ngũ Thực hiện & Thông tin Học thuật

* **Đề tài:** Xây dựng hệ thống website giới thiệu cơ sở vật chất và đặt phòng trực tuyến MeGo
* **Đơn vị:** Trường Đại học Công nghiệp TP. Hồ Chí Minh (**IUH**)
* **Giảng viên hướng dẫn:** TS. Nguyễn Vũ Lâm
* **Nhóm thực hiện (Nhóm 3):**
  1. **Nguyễn Nam Trung Nguyên** – `23640731`
  2. **Trương Trần Hùng** – `23653111`
  3. **Chìu Kim Thi** – `23633041`
  4. **Huỳnh Minh Khánh** – `23659841`
  5. **Dương Vân Anh** – `23652611`
