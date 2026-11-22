// Cấu hình sự kiện và lễ hội theo từng ngày trong năm
export type EventType =
  | 'tet'          // Tết Nguyên Đán / Xuân sum vầy (Tháng 1-2)
  | 'valentine'    // Lễ tình nhân (10/02 - 16/02)
  | 'women_day'    // Quốc tế Phụ nữ (06/03 - 09/03 & 18/10 - 21/10)
  | 'liberation'   // Đại lễ 30/4 - 1/5 & Giỗ Tổ Hùng Vương (25/04 - 03/05)
  | 'summer'       // Mùa hè rực rỡ du lịch (01/06 - 15/08)
  | 'mid_autumn'   // Tết Trung Thu (01/09 - 25/09)
  | 'halloween'    // Lễ hội Halloween (24/10 - 01/11)
  | 'christmas'    // Giáng Sinh & Mùa Đông (15/11 - 27/12)
  | 'new_year'     // Chào Năm Mới & Tết Dương Lịch (28/12 - 05/01)
  | 'daily';       // Ngày thường - Cập nhật theo buổi trong ngày

export interface EventThemeConfig {
  id: EventType;
  name: string;
  subtitle: string;
  tag: string;
  discountText: string;
  icons: { left: string; right: string; main: string };
  bannerGrad: string;
  headerGrad: string;
  headerText: string;
  accentColor: string;
  overlayMode: 'fireworks_snow' | 'petals' | 'hearts' | 'bubbles' | 'stars' | 'bats' | 'lanterns';
  themeClass: string;
  colors: {
    primary: string;
    primaryHover: string;
    accent: string;
    accentHover: string;
    bgPageLight: string;
    bgPageDark: string;
    textPrimaryLight: string;
    textPrimaryDark: string;
    borderColor: string;
  };
}

export const FESTIVAL_EVENTS: Record<EventType, EventThemeConfig> = {
  christmas: {
    id: 'christmas',
    name: 'Chúc mừng Giáng sinh',
    subtitle: 'Mùa đông ấm áp - Rộn ràng săn sale phòng & kỳ nghỉ tuyết trắng',
    tag: 'Giáng Sinh Ấm Áp',
    discountText: 'Ưu đãi đến 50% cho kỳ nghỉ cuối năm',
    icons: { left: '🎄', right: '🎁', main: '❄️' },
    bannerGrad: 'linear-gradient(90deg, #7B1113 0%, #B22222 25%, #C0392B 50%, #D4AF37 75%, #7B1113 100%)',
    headerGrad: 'linear-gradient(90deg, #FF4500, #FFD700, #FF8C00, #FF1493, #7FFF00, #00CED1, #FF4500)',
    headerText: '#FFF8E7',
    accentColor: '#FFD700',
    overlayMode: 'fireworks_snow',
    themeClass: 'festival-christmas',
    colors: {
      primary: '#9B1B30',
      primaryHover: '#B22222',
      accent: '#D4A017',
      accentHover: '#F5D060',
      bgPageLight: '#FFF9F4',
      bgPageDark: '#0E0606',
      textPrimaryLight: '#1C0D0D',
      textPrimaryDark: '#FFEFEF',
      borderColor: '#F0C2A0',
    },
  },

  new_year: {
    id: 'new_year',
    name: 'Tết Dương Lịch & Đầu Năm Mới',
    subtitle: 'Khai xuân rực rỡ - Khởi đầu hành trình mới may mắn trọn vẹn',
    tag: 'Chào Năm Mới',
    discountText: 'Lì xì chào năm mới - Giảm ngay 45%',
    icons: { left: '🎆', right: '🥂', main: '✨' },
    bannerGrad: 'linear-gradient(90deg, #4A0E17 0%, #800020 30%, #B8860B 60%, #FFD700 85%, #4A0E17 100%)',
    headerGrad: 'linear-gradient(90deg, #FFD700, #FFA500, #FF4500, #DA70D6, #FFD700)',
    headerText: '#FFFFFF',
    accentColor: '#FFD700',
    overlayMode: 'fireworks_snow',
    themeClass: 'festival-newyear',
    colors: {
      primary: '#800020',
      primaryHover: '#9A102D',
      accent: '#FFD700',
      accentHover: '#FFE57F',
      bgPageLight: '#FFFBF2',
      bgPageDark: '#0D080A',
      textPrimaryLight: '#1A0B0E',
      textPrimaryDark: '#FFF3E0',
      borderColor: '#E6C687',
    },
  },

  tet: {
    id: 'tet',
    name: 'Tết Nguyên Đán Cổ Truyền',
    subtitle: 'Tết sum vầy - Du xuân đắc lộc cùng người thân yêu',
    tag: 'Tết Giáp Xuân',
    discountText: 'Vé & Phòng Tết ưu đãi cực lớn 40%',
    icons: { left: '🧧', right: '🌸', main: '🏮' },
    bannerGrad: 'linear-gradient(90deg, #8B0000 0%, #C0392B 30%, #E67E22 60%, #F1C40F 80%, #8B0000 100%)',
    headerGrad: 'linear-gradient(90deg, #FF0000, #FFD700, #FF4500, #FF8C00, #FF0000)',
    headerText: '#FFF5E1',
    accentColor: '#FFD700',
    overlayMode: 'petals',
    themeClass: 'festival-tet',
    colors: {
      primary: '#B31B1B',
      primaryHover: '#D32F2F',
      accent: '#FFC107',
      accentHover: '#FFD54F',
      bgPageLight: '#FFFDF6',
      bgPageDark: '#120404',
      textPrimaryLight: '#210808',
      textPrimaryDark: '#FFE8E8',
      borderColor: '#F5CCA0',
    },
  },

  valentine: {
    id: 'valentine',
    name: 'Lễ Tình Nhân Valentine',
    subtitle: 'Nơi tình yêu thăng hoa - Kỳ nghỉ ngọt ngào dành riêng cho đôi lứa',
    tag: 'Valentine Lãng Mạn',
    discountText: 'Combo phòng cặp đôi lãng mạn giảm 35%',
    icons: { left: '💖', right: '🌹', main: '🍫' },
    bannerGrad: 'linear-gradient(90deg, #5C0E28 0%, #9C1B4A 35%, #D81B60 65%, #F06292 85%, #5C0E28 100%)',
    headerGrad: 'linear-gradient(90deg, #E91E63, #FF4081, #FF80AB, #F48FB1, #E91E63)',
    headerText: '#FFF0F5',
    accentColor: '#FF80AB',
    overlayMode: 'hearts',
    themeClass: 'festival-valentine',
    colors: {
      primary: '#9C1B4A',
      primaryHover: '#C2185B',
      accent: '#FF4081',
      accentHover: '#FF80AB',
      bgPageLight: '#FFF5F8',
      bgPageDark: '#12050A',
      textPrimaryLight: '#260B16',
      textPrimaryDark: '#FCE4EC',
      borderColor: '#F8BBD0',
    },
  },

  women_day: {
    id: 'women_day',
    name: 'Tôn Vinh Phái Đẹp',
    subtitle: 'Gửi trọn yêu thương & trân quý đến những người phụ nữ tuyệt vời',
    tag: 'Đặc Quyền Phái Đẹp',
    discountText: 'Tặng voucher spa & nghỉ dưỡng đến 30%',
    icons: { left: '💐', right: '🌷', main: '✨' },
    bannerGrad: 'linear-gradient(90deg, #4A154B 0%, #6B1D58 35%, #9C27B0 65%, #E91E63 85%, #4A154B 100%)',
    headerGrad: 'linear-gradient(90deg, #9C27B0, #BA68C8, #E91E63, #F06292, #9C27B0)',
    headerText: '#FFFFFF',
    accentColor: '#E1BEE7',
    overlayMode: 'petals',
    themeClass: 'festival-womenday',
    colors: {
      primary: '#7B1FA2',
      primaryHover: '#8E24AA',
      accent: '#E91E63',
      accentHover: '#F06292',
      bgPageLight: '#FAF5FB',
      bgPageDark: '#0F0611',
      textPrimaryLight: '#1C0620',
      textPrimaryDark: '#F3E5F5',
      borderColor: '#E1BEE7',
    },
  },

  liberation: {
    id: 'liberation',
    name: 'Đại Lễ 30/4 - 1/5 & Giỗ Tổ',
    subtitle: 'Kỳ nghỉ lễ vàng - Tận hưởng những chuyến đi bất tận cùng gia đình',
    tag: 'Đại Lễ Toàn Quốc',
    discountText: 'Ưu đãi nghỉ lễ dài ngày giảm đến 40%',
    icons: { left: '🇻🇳', right: '🎉', main: '⭐' },
    bannerGrad: 'linear-gradient(90deg, #8B0000 0%, #B71C1C 30%, #D32F2F 60%, #FFC107 85%, #8B0000 100%)',
    headerGrad: 'linear-gradient(90deg, #D32F2F, #FFC107, #FF5722, #FF9800, #D32F2F)',
    headerText: '#FFFDE7',
    accentColor: '#FFD700',
    overlayMode: 'stars',
    themeClass: 'festival-liberation',
    colors: {
      primary: '#B71C1C',
      primaryHover: '#C62828',
      accent: '#FFA000',
      accentHover: '#FFC107',
      bgPageLight: '#FFFAF7',
      bgPageDark: '#120505',
      textPrimaryLight: '#210A0A',
      textPrimaryDark: '#FFF8E1',
      borderColor: '#FFCCBC',
    },
  },

  summer: {
    id: 'summer',
    name: 'Mùa Hè Rực Rỡ & Biển Xanh',
    subtitle: 'Nắng vàng biển xanh - Trốn phố về với thiên đường resort nhiệt đới',
    tag: 'Thiên Đường Mùa Hè',
    discountText: 'Gói combo resort biển giải nhiệt giảm 45%',
    icons: { left: '🏖️', right: '🍹', main: '🌊' },
    bannerGrad: 'linear-gradient(90deg, #004D7A 0%, #007799 30%, #0099B8 60%, #FFB703 85%, #004D7A 100%)',
    headerGrad: 'linear-gradient(90deg, #00A8CC, #007799, #FFAAA6, #FFD3B6, #00A8CC)',
    headerText: '#F0FBFF',
    accentColor: '#FFB703',
    overlayMode: 'bubbles',
    themeClass: 'festival-summer',
    colors: {
      primary: '#006699',
      primaryHover: '#0077B6',
      accent: '#FFB703',
      accentHover: '#FFD166',
      bgPageLight: '#F3FAFD',
      bgPageDark: '#041017',
      textPrimaryLight: '#071A24',
      textPrimaryDark: '#E0F7FA',
      borderColor: '#B2EBF2',
    },
  },

  mid_autumn: {
    id: 'mid_autumn',
    name: 'Tết Trung Thu Đoàn Viên',
    subtitle: 'Đêm trăng rằm sáng trong - Gắn kết yêu thương cùng gia đình',
    tag: 'Đoàn Viên Trăng Rằm',
    discountText: 'Nghỉ dưỡng gia đình ấm cúng giảm 30%',
    icons: { left: '🥮', right: '🏮', main: '🌕' },
    bannerGrad: 'linear-gradient(90deg, #1C2340 0%, #2E3A63 35%, #D4AF37 70%, #E67E22 85%, #1C2340 100%)',
    headerGrad: 'linear-gradient(90deg, #D4AF37, #FF8C00, #F39C12, #E67E22, #D4AF37)',
    headerText: '#FFFDE8',
    accentColor: '#FFD700',
    overlayMode: 'lanterns',
    themeClass: 'festival-midautumn',
    colors: {
      primary: '#242F55',
      primaryHover: '#334277',
      accent: '#D4AF37',
      accentHover: '#F7DC6F',
      bgPageLight: '#F9F8F2',
      bgPageDark: '#090B14',
      textPrimaryLight: '#141724',
      textPrimaryDark: '#FEF9E7',
      borderColor: '#E8D8A0',
    },
  },

  halloween: {
    id: 'halloween',
    name: 'Lễ Hội Halloween Huyền Bí',
    subtitle: 'Bữa tiệc kỳ bí - Săn phòng đêm ma mị với giá bất ngờ',
    tag: 'Halloween Party',
    discountText: 'Ưu đãi giật mình giờ chót giảm đến 40%',
    icons: { left: '🎃', right: '👻', main: '🦇' },
    bannerGrad: 'linear-gradient(90deg, #210E3B 0%, #3B185F 35%, #D35400 70%, #E67E22 85%, #210E3B 100%)',
    headerGrad: 'linear-gradient(90deg, #D35400, #8E44AD, #E67E22, #9B59B6, #D35400)',
    headerText: '#FFEEDD',
    accentColor: '#E67E22',
    overlayMode: 'bats',
    themeClass: 'festival-halloween',
    colors: {
      primary: '#4A1D6D',
      primaryHover: '#5E258A',
      accent: '#D35400',
      accentHover: '#E67E22',
      bgPageLight: '#FDF7F2',
      bgPageDark: '#0C0612',
      textPrimaryLight: '#1B0E24',
      textPrimaryDark: '#FBE9E7',
      borderColor: '#E0B58D',
    },
  },

  daily: {
    id: 'daily',
    name: 'MeGo Khám Phá Mỗi Ngày',
    subtitle: 'Cập nhật giá tốt mỗi ngày - Trải nghiệm đặt phòng chuẩn 5 sao',
    tag: 'Ưu Đãi Hôm Nay',
    discountText: 'Khám phá điểm đến tuyệt vời với ưu đãi độc quyền',
    icons: { left: '⭐', right: '💎', main: '✨' },
    bannerGrad: 'linear-gradient(90deg, #0F223D 0%, #1A365D 35%, #2B4C7E 70%, #B8935A 85%, #0F223D 100%)',
    headerGrad: 'linear-gradient(90deg, #B8935A, #2B4C7E, #1A365D, #B8935A)',
    headerText: '#FFFFFF',
    accentColor: '#B8935A',
    overlayMode: 'stars',
    themeClass: 'festival-daily',
    colors: {
      primary: '#0F223D',
      primaryHover: '#1E3A5F',
      accent: '#B8935A',
      accentHover: '#D4B483',
      bgPageLight: '#FAF8F5',
      bgPageDark: '#0B111D',
      textPrimaryLight: '#141C2B',
      textPrimaryDark: '#F8FAFC',
      borderColor: '#E6E1DA',
    },
  },
};

// Hàm xác định sự kiện tự động theo ngày hiện tại trong năm
// Trả về null nếu ngày thường (không có lễ hội) → giao diện mặc định hoàn toàn
export function detectEventByDate(date: Date = new Date()): EventThemeConfig | null {
  const month = date.getMonth() + 1; // 1-12
  const day = date.getDate();

  // 1. Chào năm mới & Tết Dương lịch: 30/12 - 02/01
  if ((month === 12 && day >= 30) || (month === 1 && day <= 2)) {
    return FESTIVAL_EVENTS.new_year;
  }

  // 2. Tết Nguyên Đán Cổ Truyền: 27/01 - 04/02 (tuần lễ Tết chính)
  if ((month === 1 && day >= 27) || (month === 2 && day <= 4)) {
    return FESTIVAL_EVENTS.tet;
  }

  // 3. Lễ Tình Nhân Valentine: 10/02 - 15/02 (đúng dịp 14/02)
  if (month === 2 && day >= 10 && day <= 15) {
    return FESTIVAL_EVENTS.valentine;
  }

  // 4. Quốc tế Phụ nữ: 07/03 - 09/03 (đúng dịp 08/03)
  if (month === 3 && day >= 7 && day <= 9) {
    return FESTIVAL_EVENTS.women_day;
  }

  // 5. Đại lễ 30/4 - 1/5: 29/04 - 02/05
  if ((month === 4 && day >= 29) || (month === 5 && day <= 2)) {
    return FESTIVAL_EVENTS.liberation;
  }

  // 6. Quốc tế Thiếu nhi / Khởi động hè: 01/06 - 02/06
  if (month === 6 && day >= 1 && day <= 2) {
    return FESTIVAL_EVENTS.summer;
  }

  // 7. Tết Trung Thu: 15/09 - 18/09 (đúng dịp rằm tháng 8 Âm lịch)
  if (month === 9 && day >= 15 && day <= 18) {
    return FESTIVAL_EVENTS.mid_autumn;
  }

  // 8. Ngày Phụ nữ Việt Nam: 18/10 - 21/10 (đúng dịp 20/10)
  if (month === 10 && day >= 19 && day <= 21) {
    return FESTIVAL_EVENTS.women_day;
  }

  // 9. Lễ hội Halloween: 30/10 - 31/10 (đúng dịp 31/10)
  if (month === 10 && day >= 30 && day <= 31) {
    return FESTIVAL_EVENTS.halloween;
  }

  // 10. Giáng Sinh (Noel): 20/12 - 26/12 (đúng dịp 20 - 25/12, các ngày tháng 11 là ngày thường)
  if (month === 12 && day >= 20 && day <= 26) {
    return FESTIVAL_EVENTS.christmas;
  }

  // Ngày thường: Không có lễ hội → trả về null, giao diện mặc định hoàn toàn
  return null;
}

// Lời chào theo thời gian trong ngày
export function getDailyGreeting(
  date: Date = new Date()
): { greeting: string; icon: string } {
  const hour = date.getHours();
  let greeting = "Chào bạn";
  let icon = "✨";

  if (hour >= 5 && hour < 12) {
    greeting = "Chào buổi sáng! Chúc bạn ngày mới ngập tràn niềm vui";
    icon = "☀️";
  } else if (hour >= 12 && hour < 18) {
    greeting = "Chào buổi chiều! Tận hưởng kỳ nghỉ thư thái cùng MeGo";
    icon = "🌤️";
  } else {
    greeting = "Chào buổi tối! Săn phòng đêm giá tốt & ưu đãi giờ chót";
    icon = "🌙";
  }

  return { greeting, icon };
}
