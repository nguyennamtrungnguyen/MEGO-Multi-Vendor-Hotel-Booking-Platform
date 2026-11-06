export interface PolicySectionItem {
  id: string;
  title: string;
  badge?: string;
  content: string; // Markdown or rich text
  bullets?: string[];
  tableData?: {
    headers: string[];
    rows: string[][];
    caption?: string;
  };
  steps?: {
    step: number;
    title: string;
    description: string;
  }[];
  callout?: {
    type: "info" | "warning" | "tip" | "note";
    title?: string;
    message: string;
  };
  subsections?: {
    id: string;
    title: string;
    content: string;
    bullets?: string[];
  }[];
}

export interface PolicyDocument {
  id: string;
  slug: string;
  aliases: string[];
  title: string;
  category: string;
  metaTitle: string;
  metaDescription: string;
  lastUpdated: string;
  effectiveDate: string;
  version: string;
  summary: string;
  sections: PolicySectionItem[];
}

export const POLICIES: Record<string, PolicyDocument> = {
  "refund-policy": {
    id: "refund-policy",
    slug: "refund-policy",
    aliases: ["refund", "chinh-sach-hoan-tien"],
    title: "Chính sách hoàn tiền nhanh",
    category: "Chính sách & An tâm",
    metaTitle: "Chính sách hoàn tiền nhanh | MeGo Hotel Booking",
    metaDescription:
      "Tìm hiểu quy định, điều kiện và quy trình hoàn tiền nhanh chóng, minh bạch cho khách hàng khi hủy phòng trên nền tảng MeGo.",
    lastUpdated: "15/03/2026",
    effectiveDate: "01/01/2026",
    version: "2.1",
    summary:
      "MeGo cam kết quy trình xử lý hoàn tiền minh bạch, rõ ràng và an toàn cho khách hàng trong các trường hợp hủy phòng đúng quy định hoặc phát sinh sự cố từ phía đối tác/hệ thống.",
    sections: [
      {
        id: "truong-hop-hoan-tien",
        title: "1. Các trường hợp được hoàn tiền",
        content:
          "MeGo áp dụng chính sách bảo vệ quyền lợi tài chính cho khách hàng. Bạn sẽ được xem xét và xử lý hoàn tiền trong các trường hợp cụ thể sau:",
        subsections: [
          {
            id: "huy-dung-dieu-kien",
            title: "1.1. Khách hàng hủy phòng đúng điều kiện",
            content:
              "Khách hàng chủ động gửi yêu cầu hủy phòng trong thời hạn cho phép hủy miễn phí hoặc hủy có hoàn tiền theo chính sách áp dụng của loại phòng và cơ sở lưu trú đã đặt.",
          },
          {
            id: "khach-san-khong-cung-cap-duoc",
            title: "1.2. Khách sạn không thể cung cấp phòng đã xác nhận",
            content:
              "Khách sạn gặp tình trạng quá tải (overbooking), sự cố kỹ thuật hạ tầng (mất điện, hư hỏng đột xuất) hoặc lý do bất khả kháng mà không thể bố trí hạng phòng tương đương hoặc tốt hơn theo thỏa thuận với khách hàng.",
          },
          {
            id: "loi-he-thong-hoac-doi-tac",
            title: "1.3. Đơn bị hủy do lỗi hệ thống hoặc đối tác",
            content:
              "Giao dịch đặt phòng bị hủy bắt buộc do sự cố đồng bộ dữ liệu kỹ thuật của hệ thống MeGo hoặc đối tác khách sạn đơn phương không tiếp nhận đơn hợp lệ.",
          },
          {
            id: "da-thanh-toan-chua-xac-nhan",
            title: "1.4. Đã thanh toán nhưng đơn chưa được xác nhận",
            content:
              "Tài khoản khách hàng đã bị trừ tiền thành công tại ngân hàng/cổng thanh toán nhưng đơn hàng trên hệ thống MeGo bị hết hạn giữ phòng hoặc không thể chuyển sang trạng thái 'Đã xác nhận'.",
          },
          {
            id: "loi-giao-dich-thanh-toan",
            title: "1.5. Giao dịch thanh toán bị lỗi hoặc phát sinh không hợp lệ",
            content:
              "Phát sinh lỗi thanh toán hai lần (duplicate transaction) cho cùng một đơn đặt phòng, thanh toán sai số tiền hệ thống yêu cầu hoặc giao dịch không hợp lệ được cổng thanh toán xác nhận.",
          },
        ],
      },
      {
        id: "dieu-kien-va-muc-hoan",
        title: "2. Điều kiện và mức hoàn tiền",
        content:
          "Mức hoàn tiền phụ thuộc vào thời điểm khách hàng gửi yêu cầu hủy phòng so với giờ nhận phòng (Check-in) tiêu chuẩn của cơ sở lưu trú. Dưới đây là khung tham chiếu mặc định đề xuất của MeGo:",
        tableData: {
          headers: ["Thời điểm hủy phòng", "Mức hoàn tiền đề xuất", "Ghi chú áp dụng"],
          rows: [
            [
              "Trước ít nhất 72 giờ",
              "100% tổng tiền phòng",
              "Áp dụng cho các phòng có chính sách hủy linh hoạt tiêu chuẩn",
            ],
            [
              "Từ 24 giờ đến dưới 72 giờ",
              "50% tổng tiền phòng",
              "Khấu trừ 50% chi phí bồi hoàn giữ phòng cho đối tác lưu trú",
            ],
            [
              "Dưới 24 giờ trước giờ nhận phòng",
              "0% (Không hoàn tiền)",
              "Cơ sở lưu trú đã chuẩn bị phòng và từ chối các lượt khách khác",
            ],
          ],
          caption: "Bảng tỷ lệ hoàn tiền mặc định đề xuất trên nền tảng MeGo",
        },
        callout: {
          type: "warning",
          title: "Lưu ý quan trọng về chính sách riêng của khách sạn",
          message:
            "Bảng tỷ lệ trên là chính sách mặc định đề xuất của nền tảng. Chính sách hoàn tiền thực tế của từng khách sạn và từng loại phòng có thể khác nhau do Đối tác (Partner) tự thiết lập trong hợp đồng phòng. Đối với các hạng phòng có gắn nhãn 'Không hoàn hủy' (Non-refundable) hoặc mã giá ưu đãi đặc biệt, sẽ áp dụng điều kiện không hoàn tiền được công bố rõ tại thời điểm đặt phòng.",
        },
      },
      {
        id: "quy-trinh-hoan-tien",
        title: "3. Quy trình hoàn tiền 5 bước",
        content:
          "MeGo thiết lập quy trình hoàn tiền tự động kết hợp đối soát chặt chẽ nhằm đảm bảo tiền được hoàn trả chính xác và an toàn nhất:",
        steps: [
          {
            step: 1,
            title: "Khách gửi yêu cầu",
            description:
              "Khách hàng thao tác gửi yêu cầu hủy/hoàn tiền trực tiếp tại giao diện Quản lý đặt phòng hoặc liên hệ tổng đài hỗ trợ 24/7 của MeGo.",
          },
          {
            step: 2,
            title: "Hệ thống kiểm tra đơn và giao dịch",
            description:
              "Hệ thống kiểm tra tính hợp lệ của đơn hàng, thời gian gửi yêu cầu và đối chiếu với điều kiện hoàn hủy của khách sạn.",
          },
          {
            step: 3,
            title: "Tính phí hủy và số tiền hoàn",
            description:
              "Thuật toán tự động xác định mức phí hủy phòng (nếu có) và hiển thị rõ ràng số tiền thực tế khách hàng sẽ nhận được.",
          },
          {
            step: 4,
            title: "Thực hiện lệnh hoàn tiền",
            description:
              "MeGo phát lệnh hoàn tiền qua cổng thanh toán VNPay, tài khoản ngân hàng hoặc phương thức thanh toán ban đầu mà khách đã dùng.",
          },
          {
            step: 5,
            title: "Cập nhật trạng thái và thông báo",
            description:
              "Hệ thống cập nhật trạng thái đơn thành 'Đã hoàn tiền' và gửi thông báo xác nhận kèm mã tham chiếu qua email và SMS cho khách.",
          },
        ],
      },
      {
        id: "thoi-gian-xu-ly",
        title: "4. Thời gian xử lý & Các trạng thái hoàn tiền",
        content:
          "Thời gian tiền về tài khoản phụ thuộc vào phương thức thanh toán ban đầu và quy trình của từng ngân hàng/cổng thanh toán đối tác.",
        subsections: [
          {
            id: "thoi-gian-du-kien",
            title: "4.1. Thời gian xử lý dự kiến",
            content:
              "Thời gian hoàn tiền dự kiến thường từ 5 – 7 ngày làm việc kể từ thời điểm yêu cầu được phê duyệt. Đây là thông số cấu hình đề xuất mang tính tham chiếu, không phải cam kết cố định tuyệt đối, vì chu kỳ thanh toán thực tế phụ thuộc vào ngân hàng phát hành thẻ (đặc biệt đối với thẻ tín dụng quốc tế Visa/Mastercard có thể mất từ 7 – 15 ngày làm việc theo kỳ sao kê).",
          },
          {
            id: "cac-trang-thai-hoan-tien",
            title: "4.2. Các trạng thái hoàn tiền trên hệ thống",
            content:
              "Khách hàng có thể theo dõi tiến trình thông qua 4 trạng thái định danh chuẩn của MeGo:",
            bullets: [
              "Chờ hoàn tiền (Refund Pending): Yêu cầu hủy đã được ghi nhận, bộ phận nghiệp vụ đang kiểm tra đối soát thông tin đơn phòng.",
              "Đang xử lý (Refund Processing): Lệnh hoàn tiền đã được chuyển thành công tới cổng thanh toán VNPay hoặc ngân hàng thụ hưởng.",
              "Đã hoàn tiền (Refund Completed): Giao dịch hoàn tất, tiền đã được giải ngân về nguồn thanh toán ban đầu của khách.",
              "Hoàn tiền thất bại (Refund Failed): Giao dịch không thành công do tài khoản thụ hưởng bị khóa hoặc sai thông tin; MeGo sẽ chủ động liên hệ để giải ngân lại.",
            ],
          },
        ],
      },
      {
        id: "theo-doi-hoan-tien",
        title: "5. Hướng dẫn theo dõi trạng thái hoàn tiền",
        content:
          "Để tra cứu tiến độ hoàn tiền nhanh chóng bất kỳ lúc nào, quý khách vui lòng thực hiện theo các bước sau:",
        steps: [
          {
            step: 1,
            title: "Đăng nhập tài khoản MeGo",
            description:
              "Truy cập website hoặc ứng dụng MeGo, đăng nhập tài khoản đã sử dụng để đặt phòng.",
          },
          {
            step: 2,
            title: "Truy cập 'Quản lý đặt phòng'",
            description:
              "Nhấp vào biểu tượng tài khoản ở góc trên bên phải màn hình và chọn menu 'Quản lý đặt phòng' (My Bookings).",
          },
          {
            step: 3,
            title: "Chọn 'Chi tiết đơn'",
            description:
              "Tìm đơn phòng đã hủy và nhấn nút 'Chi tiết đơn' để xem dòng thời gian xử lý hoàn tiền và mã giao dịch đối soát.",
          },
        ],
        callout: {
          type: "tip",
          title: "Hỗ trợ 24/7 khi cần trợ giúp",
          message:
            "Nếu sau 7 ngày làm việc quý khách chưa nhận được tiền hoặc trạng thái đơn hiển thị 'Hoàn tiền thất bại', vui lòng liên hệ Hotline hỗ trợ 1900 1234 hoặc gửi email về support@mego.vn kèm Mã đơn đặt phòng để được hỗ trợ kiểm tra tức thì.",
        },
      },
    ],
  },

  "best-price": {
    id: "best-price",
    slug: "best-price",
    aliases: ["gia-tot-nhat", "dam-bao-gia"],
    title: "Đảm bảo giá tốt nhất",
    category: "Chính sách & An tâm",
    metaTitle: "Đảm bảo giá tốt nhất | MeGo Hotel Booking",
    metaDescription:
      "Cam kết mức giá minh bạch, trực tiếp từ đối tác khách sạn, không phí ẩn và hỗ trợ tối đa các chương trình ưu đãi voucher trên MeGo.",
    lastUpdated: "15/03/2026",
    effectiveDate: "01/01/2026",
    version: "2.1",
    summary:
      "MeGo cam kết tính minh bạch trong hiển thị biểu phí, kết nối mức giá trực tiếp từ hàng nghìn đối tác lưu trú uy tín, giúp khách hàng luôn nhận được giá trị xứng đáng nhất.",
    sections: [
      {
        id: "gia-phong-minh-bach",
        title: "1. Giá phòng minh bạch",
        content:
          "MeGo đề cao tiêu chí trung thực và rõ ràng trong cấu trúc biểu phí. Khách hàng luôn được cung cấp đầy đủ các thành phần cấu thành giá phòng:",
        subsections: [
          {
            id: "thanh-phan-gia",
            title: "1.1. Chi tiết cấu trúc giá hiển thị",
            content:
              "Tại mỗi bước tìm kiếm và đặt phòng, MeGo bóc tách rõ ràng các mục:",
            bullets: [
              "Giá niêm yết (Original Rate): Giá gốc theo biểu phí chuẩn do đối tác khách sạn công bố công khai.",
              "Giá ưu đãi (Discounted Rate): Mức giá đã giảm trừ trực tiếp theo thỏa thuận hợp tác giữa MeGo và khách sạn.",
              "Thuế và phụ phí (Taxes & Fees): Bao gồm thuế giá trị gia tăng (VAT) và phí phục vụ được thông báo đầy đủ trước khi chốt đơn.",
              "Voucher giảm giá (Promotion Discount): Giá trị khấu trừ từ các chương trình mã giảm giá của MeGo hoặc khách sạn.",
              "Tổng tiền thanh toán cuối cùng (Final Total): Số tiền chính xác khách hàng cần thanh toán, tuyệt đối không phụ phí ngầm.",
            ],
          },
        ],
      },
      {
        id: "chinh-sach-gia-uu-dai",
        title: "2. Chính sách giá ưu đãi",
        content:
          "Nhằm đem đến lợi ích tối đa cho khách hàng, MeGo triển khai nhiều chương trình ưu đãi đa tầng:",
        subsections: [
          {
            id: "voucher-mego",
            title: "2.1. Voucher chung của MeGo",
            content:
              "Mã ưu đãi toàn sàn được phát hành trong các chiến dịch quảng bá mùa du lịch, các ngày đôi (8/8, 9/9, 11/11...), kỳ nghỉ lễ hoặc mã chào mừng thành viên mới.",
          },
          {
            id: "voucher-khach-san",
            title: "2.2. Voucher riêng của đối tác khách sạn",
            content:
              "Các mã giảm giá độc quyền do từng đối tác lưu trú chủ động thiết lập trên hệ thống dành riêng cho cơ sở hoặc hạng phòng của họ.",
          },
          {
            id: "uu-dai-truc-tiep",
            title: "2.3. Giá ưu đãi trực tiếp",
            content:
              "Chương trình giảm giá tự động khi đặt phòng sớm (Early Bird), đặt kỳ nghỉ dài ngày (Long Stay) hoặc ưu đãi giờ chót (Last-minute Deals).",
          },
          {
            id: "mego-club-perks",
            title: "2.4. Chương trình khách hàng thành viên (MeGo Club)",
            content:
              "Thành viên tích lũy điểm thưởng qua mỗi lượt đặt phòng để nâng hạng (Silver, Gold, Diamond), hưởng mức chiết khấu thành viên lên tới 15% cùng các đặc quyền check-in sớm, miễn phí bữa sáng.",
          },
        ],
      },
      {
        id: "dieu-kien-su-dung-voucher",
        title: "3. Điều kiện sử dụng voucher",
        content:
          "Để mã ưu đãi được áp dụng hợp lệ vào đơn đặt phòng, các điều kiện sau đây phải được thỏa mãn:",
        bullets: [
          "Thời hạn hiệu lực: Voucher phải còn nằm trong khoảng thời gian có hiệu lực tính theo ngày và giờ trên hệ thống MeGo.",
          "Số lượng lượt sử dụng: Mã ưu đãi còn lượt sử dụng trong tổng ngân sách chương trình và chưa vượt quá giới hạn lượt dùng của từng tài khoản khách hàng.",
          "Giá trị đơn hàng tối thiểu: Đơn đặt phòng phải đạt mức chi tiêu tối thiểu được quy định trong thể lệ của từng mã giảm giá.",
          "Phạm vi áp dụng: Mã phải đúng danh mục khách sạn, thành phố, hạng phòng hoặc thời gian lưu trú được chương trình quy định.",
          "Tính duy nhất: Trừ các trường hợp có thông báo cho phép cộng dồn, mỗi đơn phòng thông thường chỉ được áp dụng 01 voucher giảm giá.",
        ],
      },
      {
        id: "minh-bach-gia",
        title: "4. Quy chuẩn minh bạch giá phòng",
        content:
          "Hệ thống kỹ thuật MeGo tuân thủ các quy tắc nghiêm ngặt để bảo vệ trải nghiệm của người tiêu dùng:",
        bullets: [
          "Toàn bộ chi phí cấu thành giá cuối cùng phải được hiển thị đầy đủ trên màn hình xác nhận trước khi khách hàng chuyển sang bước thanh toán.",
          "Không tự ý cộng thêm bất kỳ chi phí ẩn, bảo hiểm tự chọn không được thông báo hoặc phụ phí không minh bạch.",
          "Đối tác Partner có nghĩa vụ cập nhật chính xác mức giá và số lượng phòng trống theo thời gian thực (real-time inventory & rates).",
          "Quy chuẩn hệ thống: Giá ưu đãi của bất kỳ phòng nào bắt buộc phải nhỏ hơn giá niêm yết và luôn lớn hơn 0 VNĐ.",
        ],
      },
      {
        id: "truong-hop-khong-ap-dung",
        title: "5. Trường hợp không áp dụng & Giới hạn",
        content:
          "Khách hàng cần lưu ý các trường hợp sau đây sẽ không được áp dụng mức giá ưu đãi hoặc voucher:",
        bullets: [
          "Mã voucher đã hết hạn sử dụng hoặc hết lượt phát hành trước thời điểm xác nhận thanh toán thành công.",
          "Đơn đặt phòng sau khi thay đổi ngày lưu trú hoặc đổi hạng phòng không còn đáp ứng điều kiện tối thiểu ban đầu.",
          "Các đơn đặt phòng bị hủy sẽ không được tự động cấp lại mã voucher đã áp dụng cho đơn đó.",
        ],
        callout: {
          type: "note",
          title: "Giới hạn cam kết giá",
          message:
            "MeGo nỗ lực kết nối mức giá trực tiếp tốt nhất từ mạng lưới đối tác. Nền tảng không áp dụng chính sách cam kết hoàn tiền phần chênh lệch giá tiền mặt (Price Match Refund) tự động hoặc cam đoan giá thấp nhất tuyệt đối trong mọi thời điểm nếu chức năng này chưa được kích hoạt chính thức trên hệ thống.",
        },
      },
    ],
  },

  "booking-terms": {
    id: "booking-terms",
    slug: "booking-terms",
    aliases: ["terms", "terms-of-service", "dieu-khoan-dat-phong"],
    title: "Điều khoản & Điều kiện đặt phòng",
    category: "Pháp lý & Thỏa thuận",
    metaTitle: "Điều khoản & Điều kiện đặt phòng | MeGo Hotel Booking",
    metaDescription:
      "Quy định chi tiết về điều kiện sử dụng, quy tắc giữ phòng 10 phút, thanh toán, nhận/trả phòng, hủy phòng và đánh giá trên MeGo.",
    lastUpdated: "15/03/2026",
    effectiveDate: "01/01/2026",
    version: "3.0",
    summary:
      "Văn bản pháp lý quan trọng quy định rõ ràng quyền và nghĩa vụ giữa Khách hàng, Đối tác khách sạn và Nền tảng MeGo trong suốt quá trình tìm kiếm, đặt chỗ và lưu trú.",
    sections: [
      {
        id: "dieu-kien-su-dung",
        title: "1. Điều kiện sử dụng hệ thống",
        content:
          "MeGo phân định rõ ràng quyền hạn và điều kiện tham gia hệ thống theo từng vai trò người dùng:",
        bullets: [
          "Khách vãng lai (Guest): Được quyền tự do tìm kiếm địa điểm, xem danh sách phòng, so sánh tiện ích, xem hình ảnh và bảng giá công khai trên nền tảng.",
          "Khách hàng (Customer): Bắt buộc phải đăng ký tài khoản và đăng nhập hợp lệ để tiến hành đặt phòng, thanh toán, quản lý đơn và đánh giá khách sạn.",
          "Tính chính xác của thông tin: Khách hàng chịu trách nhiệm về tính chính xác và đầy đủ của thông tin cá nhân (Họ tên, Số điện thoại, Email) được đăng ký trên tài khoản nhằm phục vụ liên hệ và xuất trình khi check-in.",
        ],
      },
      {
        id: "dieu-kien-dat-phong",
        title: "2. Điều kiện đặt phòng hợp lệ",
        content:
          "Mỗi yêu cầu tạo đơn đặt phòng trên MeGo phải đáp ứng đầy đủ các ràng buộc nghiệp vụ kỹ thuật sau:",
        subsections: [
          {
            id: "rang-buoc-ngay-gio",
            title: "2.1. Ràng buộc ngày lưu trú và số lượng",
            content:
              "Hệ thống tự động kiểm tra và chỉ chấp nhận các yêu cầu hợp lệ:",
            bullets: [
              "Ngày nhận phòng (Check-in) phải trước ngày trả phòng (Check-out) ít nhất 01 đêm.",
              "Ngày nhận phòng không được là ngày trong quá khứ so với thời điểm thực hiện thao tác.",
              "Số lượng phòng đặt và số lượng khách lưu trú (người lớn, trẻ em) phải lớn hơn 0 và không vượt quá sức chứa tối đa của hạng phòng.",
              "Phòng phải ở trạng thái khả dụng (available) trong toàn bộ các ngày thuộc chu kỳ lưu trú.",
            ],
          },
          {
            id: "dat-ho-nguoi-khac",
            title: "2.2. Quy định đặt phòng hộ người khác",
            content:
              "MeGo cho phép người dùng đặt phòng thay cho người thân, bạn bè hoặc đối tác công tác. Tại bước nhập thông tin đặt phòng, quý khách phải cung cấp chính xác Họ tên và Số điện thoại của người lưu trú đại diện thực tế để đối tác cơ sở lưu trú tiếp đón và làm thủ tục nhận phòng thuận lợi.",
          },
        ],
      },
      {
        id: "chinh-sach-giu-phong",
        title: "3. Chính sách giữ phòng tạm thời",
        content:
          "Để tạo sự công bằng cho tất cả khách hàng và tối ưu hóa hiệu suất phòng của đối tác, MeGo áp dụng cơ chế khóa phòng thời gian thực:",
        bullets: [
          "Thời gian giữ phòng tạm thời: Thời gian giữ phòng đề xuất là 10 phút tính từ lúc khách hàng nhấn nút xác nhận đơn đặt phòng cho đến khi hoàn tất thanh toán.",
          "Tự động giải phóng phòng: Trong vòng 10 phút, nếu giao dịch thanh toán chưa thành công, phiên đặt phòng sẽ tự động hết hạn và hệ thống lập tức hoàn trả số phòng về tồn kho chung cho người khác đặt.",
          "Kiểm tra tồn kho thời gian thực: Tính năng kiểm tra tồn kho tại thời điểm thanh toán giúp loại trừ triệt để tình trạng đặt trùng phòng (overbooking).",
        ],
        callout: {
          type: "note",
          title: "Thông số giữ phòng đề xuất",
          message:
            "Thời lượng 10 phút giữ phòng là thông số cấu hình đề xuất của hệ thống MeGo nhằm cân bằng giữa sự thuận tiện cho người thanh toán và hạn chế phòng ảo cho đối tác lưu trú.",
        },
      },
      {
        id: "chinh-sach-thanh-toan",
        title: "4. Chính sách thanh toán",
        content:
          "MeGo cung cấp ba phương thức thanh toán linh hoạt và an toàn cho khách hàng:",
        subsections: [
          {
            id: "phuong-thuc-thanh-toan",
            title: "4.1. Các phương thức được hỗ trợ",
            content:
              "Khách hàng có thể lựa chọn một trong ba phương thức sau:",
            bullets: [
              "Cổng thanh toán điện tử VNPay: Thanh toán tức thì qua mã VNPAY-QR, thẻ ATM nội địa hoặc thẻ tín dụng quốc tế Visa/Mastercard.",
              "Chuyển khoản ngân hàng (VietQR / Internet Banking): Chuyển khoản theo mã đơn đặt phòng chính xác và hướng dẫn cụ thể trên màn hình.",
              "Thanh toán trực tiếp tại khách sạn (Pay at Hotel): Áp dụng đối với các cơ sở lưu trú và hạng phòng cho phép thanh toán khi nhận phòng.",
            ],
          },
          {
            id: "dieu-kien-xac-nhan-thanh-toan",
            title: "4.2. Điều kiện xác nhận đơn hàng",
            content:
              "Đơn thanh toán qua cổng VNPay chỉ được hệ thống chuyển sang trạng thái 'Đã xác nhận' khi nhận được phản hồi giao dịch thành công (mã 00) và chữ ký số hợp lệ từ cổng thanh toán. Đối với phương thức chuyển khoản, đơn cần được đối tác hoặc Admin kiểm tra và xác nhận biên lai hợp lệ trước khi phòng được đảm bảo.",
          },
        ],
      },
      {
        id: "nhan-phong-tra-phong",
        title: "5. Quy định nhận phòng và trả phòng",
        content:
          "Khách hàng cần tuân thủ các quy tắc lưu trú chuẩn của cơ sở lưu trú:",
        bullets: [
          "Xác minh thông tin: Xuất trình mã đơn đặt phòng (Booking ID) hoặc tin nhắn/email xác nhận cùng CCCD/Hộ chiếu hợp lệ của tất cả khách lưu trú.",
          "Thời gian tiêu chuẩn: Giờ nhận phòng (Check-in) thông thường từ 14:00 và giờ trả phòng (Check-out) trước 12:00 trưa (trừ khi khách sạn có quy định giờ khác).",
          "Nhận phòng sớm / Trả phòng trễ: Tùy thuộc vào tình trạng phòng trống thực tế của đối tác và có thể phát sinh phụ phí theo quy định riêng của khách sạn.",
          "Phụ phí phát sinh tại chỗ: Các dịch vụ minibar, giặt là, ẩm thực gọi riêng, dịch vụ spa hoặc bồi thường hư hỏng tài sản sẽ được khách sạn thanh toán trực tiếp khi check-out.",
        ],
      },
      {
        id: "chinh-sach-huy-phong",
        title: "6. Chính sách hủy phòng",
        content:
          "Quy định hủy phòng được thiết kế minh bạch nhằm bảo vệ cả khách hàng lẫn cơ sở lưu trú:",
        subsections: [
          {
            id: "dieu-kien-duoc-huy",
            title: "6.1. Điều kiện trạng thái được hủy",
            content:
              "Chỉ những đơn đặt phòng đang ở trạng thái 'Chờ thanh toán' hoặc 'Đã xác nhận' mới có thể thực hiện yêu cầu hủy phòng theo quy định. Các đơn đã chuyển sang trạng thái 'Đã nhận phòng' (Checked-in) hoặc 'Đã hoàn thành' không được phép hủy thông qua chức năng tự phục vụ trên hệ thống.",
          },
          {
            id: "bang-phi-huy-tham-chieu",
            title: "6.2. Bảng tham chiếu mức hoàn hủy đề xuất",
            content:
              "Khách hàng luôn được hệ thống hiển thị chi tiết mức phí hủy (nếu có) và số tiền hoàn trước khi bấm xác nhận hủy:",
          },
        ],
        tableData: {
          headers: ["Thời điểm gửi yêu cầu hủy", "Mức hoàn trả dự kiến", "Ghi chú xử lý"],
          rows: [
            ["Trước 3 ngày (>= 72 giờ)", "Hoàn 100%", "Hủy miễn phí hoàn toàn theo chính sách tiêu chuẩn"],
            ["Từ 1 đến 3 ngày (24h - 72h)", "Hoàn 50%", "Khấu trừ 50% tiền phòng bù đắp giữ chỗ cho khách sạn"],
            ["Dưới 24 giờ trước giờ check-in", "Không hoàn tiền (0%)", "Áp dụng phí hủy bằng 100% giá trị đơn đặt phòng"],
          ],
          caption: "Bảng ví dụ minh họa chính sách hoàn hủy tham chiếu",
        },
        callout: {
          type: "warning",
          title: "Ưu tiên chính sách Partner thiết lập",
          message:
            "Bảng tỷ lệ trên mang tính ví dụ tham chiếu. MeGo luôn ưu tiên áp dụng chính sách hủy phòng thực tế do chính Đối tác thiết lập riêng cho từng khách sạn và từng loại phòng. Vui lòng xem kỹ mục 'Chính sách hủy phòng' trong chi tiết phòng trước khi thanh toán.",
        },
      },
      {
        id: "chinh-sach-no-show",
        title: "7. Chính sách khách không đến nhận phòng (No-Show)",
        content:
          "Trường hợp khách hàng không đến nhận phòng trong ngày check-in mà không thông báo bằng văn bản hoặc liên hệ với khách sạn trước giờ quy định:",
        bullets: [
          "Khách sạn có quyền cập nhật trạng thái đơn phòng thành 'Không đến nhận phòng' (No-Show).",
          "Phòng đã giữ sẽ được giải phóng cho khách vãng lai khác theo quy định vận hành của khách sạn.",
          "Mức phí no-show và quyền hoàn tiền (nếu có) tuân theo chính sách cụ thể của từng khách sạn (thường áp dụng tính phí 100% chi phí đêm đầu tiên hoặc toàn bộ đơn đặt phòng).",
        ],
      },
      {
        id: "danh-gia-khach-san",
        title: "8. Quy chế đánh giá khách sạn",
        content:
          "Hệ thống đánh giá trên MeGo hướng tới sự chân thực, công tâm và xây dựng môi trường du lịch văn minh:",
        bullets: [
          "Điều kiện gửi đánh giá: Chỉ những đơn đặt phòng có trạng thái 'Đã hoàn thành' (khách đã thực tế lưu trú và hoàn tất thủ tục trả phòng) mới được phép gửi đánh giá sao và bình luận.",
          "Số lượng đánh giá: Mỗi đơn phòng hoàn tất chỉ được đánh giá 01 lần theo quy định hệ thống; khách hàng được phép chỉnh sửa đánh giá tối đa 01 lần.",
          "Quyền của Đối tác: Partner có quyền gửi phản hồi công khai dưới đánh giá của khách hàng và báo cáo các đánh giá vi phạm quy chuẩn cộng đồng.",
          "Quyền của Ban Quản trị: Admin MeGo có toàn quyền kiểm duyệt, tạm ẩn hoặc xóa vĩnh viễn các đánh giá có ngôn từ tục tĩu, vu khống, quảng cáo rác hoặc sai sự thật.",
        ],
      },
    ],
  },

  "payment-security": {
    id: "payment-security",
    slug: "payment-security",
    aliases: ["privacy", "privacy-policy", "bao-mat-thanh-toan"],
    title: "Bảo mật thông tin thanh toán",
    category: "Bảo mật & Quyền riêng tư",
    metaTitle: "Bảo mật thông tin thanh toán | MeGo Hotel Booking",
    metaDescription:
      "Cam kết bảo mật giao dịch, mã hóa mật khẩu bcrypt, chuẩn bảo mật Spring Security JWT, xác thực chữ ký VNPay và không lưu thông tin thẻ thô trên MeGo.",
    lastUpdated: "15/03/2026",
    effectiveDate: "01/01/2026",
    version: "2.1",
    summary:
      "MeGo áp dụng các tiêu chuẩn an ninh thông tin khắt khe nhất để bảo vệ an toàn tuyệt đối cho mọi dữ liệu giao dịch tài chính và thông tin người dùng.",
    sections: [
      {
        id: "thong-tin-giao-dich",
        title: "1. Thông tin giao dịch được quản lý",
        content:
          "Để hỗ trợ xác thực đơn phòng và đối soát tài chính minh bạch, MeGo chỉ lưu trữ các thông tin giao dịch cần thiết sau:",
        bullets: [
          "Mã đặt phòng (Booking Code / Booking ID).",
          "Mã giao dịch hệ thống và mã giao dịch do cổng thanh toán cấp (Transaction ID / VNPay Ref).",
          "Số tiền thanh toán thực tế và loại tiền tệ (VND).",
          "Phương thức thanh toán khách hàng lựa chọn (VNPay, VietQR, Tiền mặt tại khách sạn).",
          "Thời gian khởi tạo đơn và thời gian ghi nhận thanh toán thành công.",
          "Trạng thái giao dịch (Chờ thanh toán, Thành công, Thất bại, Đã hoàn tiền).",
        ],
      },
      {
        id: "cac-phuong-thuc-thanh-toan",
        title: "2. Các phương thức thanh toán bảo mật",
        content:
          "Mọi kênh thanh toán tích hợp trên MeGo đều được lựa chọn kỹ lưỡng theo các chuẩn an toàn tài chính quốc gia:",
        subsections: [
          {
            id: "vnpay-channel",
            title: "2.1. Cổng thanh toán trực tuyến VNPay",
            content:
              "Cổng thanh toán được cấp phép bởi Ngân hàng Nhà nước Việt Nam, hỗ trợ quét mã VNPAY-QR từ hơn 40 ứng dụng ngân hàng, thẻ ghi nợ nội địa và thẻ thanh toán quốc tế Visa/Mastercard/JCB.",
          },
          {
            id: "bank-transfer-channel",
            title: "2.2. Chuyển khoản ngân hàng (VietQR)",
            content:
              "Hệ thống tạo mã QR động theo chuẩn VietQR NAPAS 247, tự động điền đúng số tiền và nội dung đơn phòng, hạn chế tối đa sai sót khi chuyển khoản thủ công.",
          },
          {
            id: "hotel-pay-channel",
            title: "2.3. Thanh toán tại chỗ khi nhận phòng",
            content:
              "Khách hàng thanh toán trực tiếp bằng tiền mặt hoặc thẻ qua máy POS tại quầy lễ tân của đối tác lưu trú khi làm thủ tục check-in.",
          },
        ],
      },
      {
        id: "tieu-chuan-bao-mat",
        title: "3. Tiêu chuẩn và giải pháp bảo mật kỹ thuật",
        content:
          "MeGo xây dựng hạ tầng kỹ thuật với nhiều lớp phòng thủ an ninh hiện đại:",
        bullets: [
          "Không lưu dữ liệu thẻ ngân hàng thô: MeGo TUYỆT ĐỐI KHÔNG lưu trữ số thẻ ngân hàng đầy đủ, ngày hết hạn hoặc mã bí mật CVV/CVC trên máy chủ hay cơ sở dữ liệu. Toàn bộ thông tin thẻ được nhập và mã hóa an toàn trên giao diện đạt chuẩn bảo mật quốc tế PCI-DSS của cổng thanh toán đối tác.",
          "Mã hóa mật khẩu một chiều BCrypt: Toàn bộ mật khẩu của tài khoản khách hàng đều được băm bằng thuật toán BCrypt kèm muối bảo mật (salt), đảm bảo ngay cả quản trị viên hệ thống cũng không thể đọc được mật khẩu gốc.",
          "Xác thực phân quyền Spring Security + JWT: Sử dụng cơ chế JSON Web Token (JWT) có thời hạn hiệu lực, kiểm soát nghiêm ngặt theo vai trò người dùng (Customer, Partner, Admin), ngăn chặn truy cập trái phép.",
          "Kiểm tra chữ ký số giao dịch (Secure Hash): Mọi thông báo thanh toán trả về từ VNPay (IPN/Return URL) đều được kiểm tra chữ ký mã hóa SHA-256 đối chiếu với Secret Key, ngăn ngừa mọi hành vi giả mạo gói tin.",
          "Đối chiếu mã giao dịch và số tiền: Hệ thống tự động so khớp mã đơn, mã giao dịch ngân hàng và số tiền thực thu trước khi mở khóa trạng thái phòng.",
          "Kiểm soát tính độc lập giao dịch (Idempotency): Tránh lỗi trừ tiền hai lần hoặc kích hoạt hai lần khi cổng thanh toán gửi nhiều callback cùng lúc.",
          "Phân quyền truy cập dữ liệu: Dữ liệu tài chính chỉ được phép truy cập bởi các tài khoản có thẩm quyền quản trị theo quy trình bảo mật nội bộ nghiêm ngặt.",
        ],
      },
      {
        id: "xu-ly-su-co",
        title: "4. Quy trình xử lý sự cố giao dịch",
        content:
          "MeGo xây dựng quy trình tiếp nhận và đối soát nhanh chóng cho các tình huống sự cố thanh toán:",
        tableData: {
          headers: ["Tình huống sự cố", "Nguyên nhân khả dĩ", "Phương án xử lý của MeGo"],
          rows: [
            [
              "VNPay không phản hồi",
              "Sự cố gián đoạn đường truyền kết nối mạng",
              "Hệ thống tự động kích hoạt tiến trình kiểm tra trạng thái giao dịch (QueryDR) hoặc xử lý qua webhook IPN ngầm.",
            ],
            [
              "Bị trừ tiền nhưng đơn chưa cập nhật",
              "Độ trễ phản hồi từ ngân hàng phát hành",
              "Khách cung cấp mã tham chiếu ngân hàng, bộ phận kế toán MeGo sẽ đối soát thủ công và kích hoạt đơn trong 15-30 phút.",
            ],
            [
              "Giao dịch sai số tiền hoặc trùng lặp",
              "Khách bấm thanh toán lặp hoặc lỗi mạng",
              "Hệ thống kiểm tra lịch sử và thực hiện lệnh hoàn lại khoản thanh toán thừa về tài khoản khách hàng.",
            ],
            [
              "Hoàn tiền thất bại",
              "Tài khoản thụ hưởng bị đóng hoặc sai thông tin",
              "Tổng đài liên hệ khách hàng để nhận thông tin số tài khoản hợp lệ khác và tiến hành giải ngân lại.",
            ],
          ],
          caption: "Quy trình đối soát và xử lý các sự cố giao dịch thanh toán",
        },
      },
      {
        id: "trach-nhiem-khach-hang",
        title: "5. Trách nhiệm của khách hàng",
        content:
          "Bảo mật tài khoản là sự phối hợp hai chiều giữa MeGo và người dùng. Chúng tôi khuyến nghị quý khách tuân thủ các nguyên tắc sau:",
        bullets: [
          "Bảo mật thông tin đăng nhập: Không chia sẻ mật khẩu tài khoản MeGo cho bất kỳ ai, kể cả người thân.",
          "Tuyệt đối không chia sẻ mã OTP: Không cung cấp mã OTP của ngân hàng hoặc cổng thanh toán cho bất kỳ cá nhân nào, kể cả nhân viên tự xưng là MeGo.",
          "Kiểm tra thông tin trước khi xác nhận: Luôn kiểm tra kỹ số tiền thanh toán, tên đơn vị thụ hưởng trên màn hình thanh toán trước khi nhập mã xác thực.",
          "Sử dụng kênh chính thức: Chỉ tiến hành giao dịch thanh toán trực tiếp qua website/ứng dụng chính thức của MeGo, không chuyển tiền vào các tài khoản cá nhân không rõ nguồn gốc.",
        ],
      },
    ],
  },

  "operating-regulations": {
    id: "operating-regulations",
    slug: "operating-regulations",
    aliases: ["operating", "quy-che-hoat-dong"],
    title: "Quy chế hoạt động MeGo",
    category: "Pháp lý & Vận hành",
    metaTitle: "Quy chế hoạt động sàn TMĐT | MeGo Hotel Booking",
    metaDescription:
      "Quy chế hoạt động nền tảng MeGo: quyền và trách nhiệm của Guest, Customer, Partner, Admin, quy chuẩn nội dung và giải quyết tranh chấp.",
    lastUpdated: "15/03/2026",
    effectiveDate: "01/01/2026",
    version: "2.5",
    summary:
      "Văn bản quy định toàn bộ nguyên tắc vận hành sàn thương mại điện tử du lịch MeGo, xác định rõ quyền lợi và nghĩa vụ của 4 vai trò chủ thể nhằm đảm bảo môi trường kinh doanh minh bạch và bền vững.",
    sections: [
      {
        id: "mo-hinh-hoat-dong",
        title: "1. Mô hình hoạt động và 4 vai trò",
        content:
          "MeGo hoạt động theo mô hình nền tảng kết nối trực tuyến đa đối tác (Multi-Vendor Hospitality Platform), phục vụ 4 nhóm đối tượng chính:",
        subsections: [
          {
            id: "vai-tro-guest",
            title: "1.1. Guest (Khách truy cập vãng lai)",
            content:
              "Khách chưa đăng ký hoặc chưa đăng nhập. Có quyền xem danh sách khách sạn, tra cứu thông tin phòng, tiện ích, vị trí bản đồ, giá niêm yết và đánh giá của khách đã lưu trú.",
          },
          {
            id: "vai-tro-customer",
            title: "1.2. Customer (Khách hàng đặt phòng)",
            content:
              "Khách hàng đã đăng ký và kích hoạt tài khoản hợp lệ. Được thực hiện đặt phòng, áp dụng mã ưu đãi, thanh toán, quản lý lịch sử đặt phòng và gửi đánh giá chất lượng dịch vụ.",
          },
          {
            id: "vai-tro-partner",
            title: "1.3. Partner (Đối tác cơ sở lưu trú)",
            content:
              "Chủ cơ sở khách sạn, resort, căn hộ hoặc người đại diện được ủy quyền. Được cung cấp công cụ quản trị (Partner Portal) để quản lý phòng ốc, thiết lập giá bán, cập nhật tồn kho, xử lý nhận/trả phòng và theo dõi doanh thu.",
          },
          {
            id: "vai-tro-admin",
            title: "1.4. Admin (Quản trị viên hệ thống MeGo)",
            content:
              "Đội ngũ vận hành nền tảng MeGo chịu trách nhiệm xét duyệt hồ sơ đối tác, kiểm duyệt nội dung, quản lý khuyến mãi, giám sát tuân thủ quy chế và điều phối hỗ trợ khách hàng.",
          },
        ],
      },
      {
        id: "quyen-nghia-vu-customer",
        title: "2. Quyền và trách nhiệm của Customer",
        content:
          "Khách hàng sử dụng dịch vụ trên nền tảng MeGo có các quyền và trách nhiệm sau:",
        bullets: [
          "Quyền tìm kiếm & Đặt phòng: Tự do tìm kiếm, so sánh và lựa chọn các dịch vụ lưu trú phù hợp với nhu cầu.",
          "Quyền thanh toán an toàn: Sử dụng các phương thức thanh toán bảo mật được MeGo xác thực.",
          "Quyền hủy phòng & Hoàn tiền: Được quyền hủy phòng và yêu cầu hoàn trả chi phí theo đúng điều kiện của khách sạn đã đặt.",
          "Quyền đánh giá: Gửi nhận xét và xếp hạng sao trung thực sau khi hoàn thành kỳ nghỉ để đóng góp ý kiến cộng đồng.",
          "Trách nhiệm bảo mật tài khoản: Quản lý an toàn thông tin tài khoản đăng nhập cá nhân.",
          "Trách nhiệm tuân thủ nội quy: Cung cấp giấy tờ tùy thân hợp lệ khi nhận phòng và tuân thủ các quy định chung của cơ sở lưu trú.",
        ],
      },
      {
        id: "quyen-nghia-vu-partner",
        title: "3. Quyền và trách nhiệm của Partner",
        content:
          "Đối tác khách sạn tham gia nền tảng MeGo có các quyền và nghĩa vụ cụ thể:",
        bullets: [
          "Đăng ký và xác minh hồ sơ: Cung cấp đầy đủ giấy phép đăng ký kinh doanh cơ sở lưu trú, hồ sơ phòng cháy chữa cháy và giấy chứng nhận an ninh trật tự để Admin xét duyệt.",
          "Cập nhật thông tin trung thực: Khai báo chính xác thông tin khách sạn, hình ảnh thực tế, tiện nghi và số lượng phòng khả dụng.",
          "Quản lý loại phòng và tồn kho: Chủ động quản lý danh mục phòng và cập nhật tình trạng tồn kho theo thời gian thực nhằm tránh overbooking.",
          "Thiết lập giá linh hoạt: Cấu hình giá bán theo ngày thường, cuối tuần, ngày lễ và theo từng mùa vụ.",
          "Thiết lập chính sách vận hành: Chủ động cấu hình giờ nhận/trả phòng, chính sách hủy phòng, chính sách no-show, phụ thu trẻ em và quy định thú cưng.",
          "Xử lý đơn và phục vụ khách: Tiếp nhận đơn, xác nhận, thực hiện quy trình Check-in / Check-out chu đáo theo đúng cam kết chất lượng.",
          "Phối hợp xử lý hủy phòng: Xử lý kịp thời và thỏa đáng các yêu cầu hủy phòng hoặc đổi lịch theo quy định.",
          "Đối soát và thanh toán: Theo dõi báo cáo doanh thu, hoa hồng nền tảng và đối soát tài chính minh bạch theo kỳ.",
          "Phản hồi đánh giá: Trả lời văn minh và cầu thị đối với các đánh giá của khách hàng.",
        ],
      },
      {
        id: "quyen-han-admin",
        title: "4. Quyền hạn của Ban Quản trị Admin",
        content:
          "Ban Quản trị MeGo giữ vai trò giám sát, vận hành và đảm bảo sự công bằng của toàn bộ nền tảng:",
        bullets: [
          "Quản lý tài khoản: Cấp phép, phân quyền, cảnh cáo hoặc đình chỉ tài khoản người dùng và đối tác có dấu hiệu vi phạm quy chế.",
          "Xét duyệt đối tác: Thẩm định tính pháp lý và năng lực cung cấp dịch vụ của các cơ sở lưu trú trước khi cho phép mở bán.",
          "Quản lý khách sạn: Kiểm duyệt thông tin, hình ảnh niêm yết của khách sạn để đảm bảo tính xác thực.",
          "Quản lý giao dịch và đối soát: Giám sát toàn bộ luồng thanh toán, hoa hồng và phê duyệt các lệnh hoàn tiền.",
          "Quản lý khuyến mãi: Phát hành, điều phối và phân bổ ngân sách các chương trình voucher ưu đãi toàn sàn.",
          "Kiểm duyệt nội dung: Rà soát, ẩn hoặc gỡ bỏ các đánh giá, hình ảnh vi phạm thuần phong mỹ tục hoặc chứa nội dung tiêu cực sai sự thật.",
          "Bảo đảm an ninh kỹ thuật: Duy trì sự ổn định, an toàn dữ liệu và tính sẵn sàng của hạ tầng công nghệ.",
        ],
      },
      {
        id: "quy-dinh-noi-dung",
        title: "5. Quy định nội dung và hành vi nghiêm cấm",
        content:
          "Nhằm xây dựng môi trường giao dịch lành mạnh, MeGo nghiêm cấm tuyệt đối các hành vi sau:",
        bullets: [
          "Cấm đánh giá giả mạo: Tạo tài khoản ảo để tự đánh giá nâng điểm cơ sở của mình hoặc viết bình luận tiêu cực vu khống đối thủ cạnh tranh.",
          "Cấm phát tán thông tin sai lệch: Đăng tải hình ảnh sai thực tế, thông tin tiện ích phòng gian dối hoặc thông báo giá không chính xác.",
          "Cấm nội dung phản cảm, xúc phạm: Đăng tải bình luận chứa ngôn từ thô tục, bôi nhọ danh dự, khiêu dâm, bạo lực hoặc vi phạm thuần phong mỹ tục.",
          "Cấm gian lận giao dịch: Sử dụng thẻ đánh cắp, rửa tiền, tạo đơn ảo để trục lợi điểm thưởng hoặc lạm dụng mã giảm giá.",
          "Cấm tấn công hệ thống: Mọi hành vi dò quét lỗ hổng, phát tán mã độc, tấn công từ chối dịch vụ (DDoS) hoặc xâm nhập trái phép cơ sở dữ liệu.",
        ],
      },
      {
        id: "xu-ly-vi-pham",
        title: "6. Quy trình và chế tài xử lý vi phạm",
        content:
          "Tùy theo tính chất và mức độ vi phạm, Ban Quản trị MeGo áp dụng các mức chế tài sau:",
        subsections: [
          {
            id: "muc-che-tai",
            title: "6.1. Các mức chế tài",
            content: "Hệ thống chế tài được phân cấp theo 5 mức độ tăng dần:",
            bullets: [
              "Mức 1 - Nhắc nhở & Cảnh cáo: Áp dụng cho các vi phạm lần đầu, mang tính sơ suất và chưa gây hậu quả đáng kể.",
              "Mức 2 - Yêu cầu khắc phục: Buộc đối tác hoặc người dùng chỉnh sửa thông tin sai lệch trong vòng 24 - 48 giờ, tạm ẩn nội dung chưa chuẩn.",
              "Mức 3 - Hạn chế tính năng: Giới hạn quyền tạo đơn phòng mới, thu hồi mã giảm giá hoặc tạm hạ hiển thị khách sạn trên kết quả tìm kiếm.",
              "Mức 4 - Tạm khóa tài khoản: Khóa tài khoản tạm thời từ 7 đến 30 ngày để làm rõ hành vi gian lận.",
              "Mức 5 - Chấm dứt vĩnh viễn: Đóng băng tài khoản vĩnh viễn, đơn phương chấm dứt hợp đồng hợp tác với Partner và chuyển hồ sơ sang cơ quan công an xử lý nếu có dấu hiệu hình sự.",
            ],
          },
        ],
      },
      {
        id: "giai-quyet-khieu-nai",
        title: "7. Cơ chế tiếp nhận và giải quyết khiếu nại",
        content:
          "MeGo thiết lập quy trình giải quyết tranh chấp công bằng, minh bạch với sự phối hợp chặt chẽ giữa 3 bên:",
        bullets: [
          "Phạm vi giải quyết: Xử lý các khiếu nại liên quan đến đơn đặt phòng, sự cố thanh toán, chậm hoàn tiền, chênh lệch chất lượng phòng thực tế so với quảng cáo, tranh chấp hoa hồng Partner và bảo mật tài khoản.",
          "Kênh tiếp nhận: Khách hàng và Đối tác có thể gửi yêu cầu hỗ trợ qua Hotline 1900 1234, email support@mego.vn hoặc biểu mẫu khiếu nại trực tuyến trên hệ thống.",
          "Thời hạn phản hồi: MeGo tiếp nhận và liên hệ lại trong vòng 24 giờ làm việc. Thời gian xử lý dứt điểm tùy thuộc vào tính chất phức tạp của vụ việc nhưng cam kết không quá 07 ngày làm việc.",
          "Nguyên tắc hòa giải: MeGo đóng vai trò trung gian hòa giải trên tinh thần tôn trọng quyền lợi chính đáng của người tiêu dùng và uy tín của đối tác lưu trú.",
        ],
      },
    ],
  },

  cookies: {
    id: "cookies",
    slug: "cookies",
    aliases: ["cookie-policy"],
    title: "Chính sách Cookie",
    category: "Quyền riêng tư",
    metaTitle: "Chính sách Cookie | MeGo Hotel Booking",
    metaDescription:
      "Cách thức MeGo sử dụng Cookie và các công nghệ lưu trữ dữ liệu để tối ưu hóa trải nghiệm duyệt web và bảo mật người dùng.",
    lastUpdated: "15/03/2026",
    effectiveDate: "01/01/2026",
    version: "1.2",
    summary:
      "Chính sách này giải thích cách thức MeGo sử dụng cookie để lưu tùy chọn tìm kiếm, giữ phiên đăng nhập và mang lại trải nghiệm tiện lợi nhất cho quý khách.",
    sections: [
      {
        id: "cookie-khai-niem",
        title: "1. Cookie là gì?",
        content:
          "Cookie là các tệp văn bản nhỏ được lưu trên trình duyệt của người dùng khi truy cập website MeGo nhằm ghi nhớ các tùy chọn cá nhân và trạng thái đăng nhập.",
      },
      {
        id: "muc-dich-cookie",
        title: "2. Mục đích sử dụng Cookie tại MeGo",
        content: "Chúng tôi sử dụng cookie cho các mục đích thiết yếu sau:",
        bullets: [
          "Duy trì phiên làm việc: Giữ trạng thái đăng nhập tài khoản an toàn giữa các trang.",
          "Ghi nhớ tùy chọn: Lưu bộ lọc tìm kiếm (điểm đến, khoảng ngày nhận phòng, số lượng khách).",
          "Phân tích hiệu năng: Thu thập số liệu truy cập ẩn danh nhằm nâng cấp tốc độ tải trang.",
        ],
      },
      {
        id: "quan-ly-cookie",
        title: "3. Quản lý và tùy chỉnh Cookie",
        content:
          "Quý khách có thể tùy ý cho phép hoặc từ chối cookie bất kỳ lúc nào thông qua phần Cài đặt nâng cao của trình duyệt web (Chrome, Edge, Safari, Firefox).",
      },
    ],
  },

  "mego-club": {
    id: "mego-club",
    slug: "mego-club",
    aliases: ["loyalty-policy"],
    title: "Chính sách quyền lợi MeGo Club",
    category: "Chương trình thành viên",
    metaTitle: "Quy chế hội viên MeGo Club | MeGo Hotel Booking",
    metaDescription:
      "Chi tiết các quyền lợi, tỷ lệ tích điểm và quy định ưu đãi dành riêng cho Hội viên MeGo Club trên toàn hệ thống.",
    lastUpdated: "15/03/2026",
    effectiveDate: "01/01/2026",
    version: "2.0",
    summary:
      "Chương trình tri ân khách hàng thân thiết với nhiều đặc quyền hấp dẫn như giảm giá trực tiếp, tích điểm quy đổi đêm nghỉ miễn phí và ưu đãi check-in sớm.",
    sections: [
      {
        id: "dieu-kien-hoi-vien",
        title: "1. Điều kiện tham gia Hội viên MeGo Club",
        content:
          "Mọi khách hàng đăng ký tài khoản MeGo thành công đều được tự động kích hoạt hạng hội viên Khởi đầu (Member) hoàn toàn miễn phí.",
      },
      {
        id: "quyen-loi-cac-hang",
        title: "2. Quyền lợi theo từng hạng hội viên",
        content:
          "Hệ thống xếp hạng dựa trên số đêm nghỉ hoàn thành trong vòng 12 tháng:",
        tableData: {
          headers: ["Hạng hội viên", "Điều kiện tích lũy", "Đặc quyền độc quyền"],
          rows: [
            ["Member", "Đăng ký mới", "Giảm 5% cho đơn đặt phòng đầu tiên"],
            ["Silver", "Từ 5 đêm nghỉ", "Giảm thêm 10%, ưu tiên nhận phòng sớm miễn phí"],
            ["Gold", "Từ 15 đêm nghỉ", "Giảm 15%, nâng hạng phòng miễn phí tùy tình trạng phòng"],
            ["Diamond", "Từ 30 đêm nghỉ", "Giảm 20%, miễn phí bữa sáng và hỗ trợ concierge riêng 24/7"],
          ],
          caption: "Bảng phân cấp quyền lợi hội viên MeGo Club",
        },
      },
    ],
  },
};

export const getPolicyBySlug = (slug: string): PolicyDocument | undefined => {
  if (!slug) return undefined;
  const cleanSlug = slug.toLowerCase().trim();
  if (POLICIES[cleanSlug]) return POLICIES[cleanSlug];
  return Object.values(POLICIES).find(
    (p) => p.slug === cleanSlug || p.aliases.includes(cleanSlug)
  );
};

export const POLICY_NAV_LIST = [
  {
    id: "refund-policy",
    label: "Chính sách hoàn tiền nhanh",
    path: "/policies/refund-policy",
    shortLabel: "Hoàn tiền nhanh",
    category: "Chính sách & An tâm",
    iconName: "CurrencyExchange",
  },
  {
    id: "best-price",
    label: "Đảm bảo giá tốt nhất",
    path: "/policies/best-price",
    shortLabel: "Giá tốt nhất",
    category: "Chính sách & An tâm",
    iconName: "LocalOffer",
  },
  {
    id: "booking-terms",
    label: "Điều khoản & Điều kiện đặt phòng",
    path: "/policies/booking-terms",
    shortLabel: "Điều khoản đặt phòng",
    category: "Pháp lý & Thỏa thuận",
    iconName: "Gavel",
  },
  {
    id: "payment-security",
    label: "Bảo mật thông tin thanh toán",
    path: "/policies/payment-security",
    shortLabel: "Bảo mật thanh toán",
    category: "Bảo mật & Quyền riêng tư",
    iconName: "Security",
  },
  {
    id: "operating-regulations",
    label: "Quy chế hoạt động MeGo",
    path: "/policies/operating-regulations",
    shortLabel: "Quy chế hoạt động",
    category: "Pháp lý & Vận hành",
    iconName: "Rule",
  },
];
