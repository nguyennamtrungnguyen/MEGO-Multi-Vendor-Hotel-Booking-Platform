import React, { useState } from "react";

export interface CreateStaffPayload {
  fullName: string;
  email: string;
  phone: string;
  password: string;
  systemRole: "ADMIN" | "PARTNER_STAFF";
  rbacRoleCode: string;
  department: string;
}

interface CreateStaffModalProps {
  isOpen: boolean;
  onClose: () => void;
  onConfirm: (payload: CreateStaffPayload) => Promise<void> | void;
}

const RBAC_ROLES = [
  { code: "CONTENT_MOD", label: "Content Moderator (Kiểm duyệt nội dung & Đánh giá)" },
  { code: "FINANCE_ADMIN", label: "Finance Admin (Kế toán & Đối soát Payout)" },
  { code: "CUSTOMER_SUPPORT", label: "Customer Support (Chăm sóc khách hàng & Đơn phòng)" },
  { code: "HOTEL_ONBOARDING", label: "Hotel Onboarding (Thẩm định hồ sơ đối tác)" },
  { code: "RISK_ANALYST", label: "Fraud & Risk Analyst (Kiểm soát gian lận)" },
  { code: "SUPER_ADMIN", label: "Super Admin (Toàn quyền hệ thống Root L4)" },
];

export const CreateStaffModal: React.FC<CreateStaffModalProps> = ({
  isOpen,
  onClose,
  onConfirm,
}) => {
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [phone, setPhone] = useState("");
  const [password, setPassword] = useState("Admin@123");
  const [showPassword, setShowPassword] = useState(false);
  const [systemRole, setSystemRole] = useState<"ADMIN" | "PARTNER_STAFF">("ADMIN");
  const [rbacRoleCode, setRbacRoleCode] = useState("CONTENT_MOD");
  const [department, setDepartment] = useState("Khối Vận hành Sàn MeGo");
  const [submitting, setSubmitting] = useState(false);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!fullName.trim() || !email.trim()) return;
    setSubmitting(true);
    try {
      await onConfirm({
        fullName: fullName.trim(),
        email: email.trim(),
        phone: phone.trim(),
        password: password.trim() || "Admin@123",
        systemRole,
        rbacRoleCode: systemRole === "ADMIN" ? rbacRoleCode : "",
        department: department.trim() || "Khối Vận hành Sàn MeGo",
      });
      setFullName("");
      setEmail("");
      setPhone("");
      setPassword("Admin@123");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 sm:p-6 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="bg-white w-full max-w-xl rounded-3xl shadow-2xl border border-slate-200 overflow-hidden animate-in zoom-in-95 duration-150">
        {/* Header */}
        <div className="p-5 sm:p-6 pb-4 border-b border-slate-100 flex items-start justify-between gap-4">
          <div className="flex items-start gap-3">
            <div className="w-10 h-10 rounded-2xl bg-blue-100 text-blue-600 flex items-center justify-center shrink-0">
              <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M18 9v3m0 0v3m0-3h3m-3 0h-3m-2-5a4 4 0 11-8 0 4 4 0 018 0zM3 20a6 6 0 0112 0v1H3v-1z" />
              </svg>
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-base sm:text-lg font-bold text-slate-900 leading-none">
                  Thêm tài khoản Admin / Nhân viên
                </h3>
                <span className="px-2 py-0.5 rounded text-[10px] font-extrabold uppercase bg-blue-600 text-white tracking-wider">
                  RBAC IAM
                </span>
              </div>
              <p className="text-xs text-slate-500 mt-1 leading-relaxed">
                Khởi tạo tài khoản nhân sự vận hành sàn hoặc nhân viên hỗ trợ đối tác và gán nhóm quyền RBAC.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100 transition-colors cursor-pointer"
          >
            ✕
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSubmit} className="p-5 sm:p-6 space-y-4 text-xs">
          {/* Chọn loại tài khoản */}
          <div className="space-y-1.5">
            <label className="font-bold text-slate-700 block">
              Phân hệ tài khoản nhân sự <span className="text-rose-500">*</span>
            </label>
            <div className="grid grid-cols-2 gap-2.5">
              <label
                className={`p-3 rounded-xl border cursor-pointer transition-all flex items-start gap-2.5 ${
                  systemRole === "ADMIN"
                    ? "border-blue-600 bg-blue-50/50 text-blue-900 shadow-2xs"
                    : "border-slate-200 hover:bg-slate-50 text-slate-700"
                }`}
              >
                <input
                  type="radio"
                  name="systemRole"
                  checked={systemRole === "ADMIN"}
                  onChange={() => setSystemRole("ADMIN")}
                  className="mt-0.5 w-3.5 h-3.5 text-blue-600"
                />
                <div>
                  <div className="font-bold text-xs">🛡️ Quản trị viên / Nhân sự Sàn (ADMIN)</div>
                  <div className="text-[10px] text-slate-500 mt-0.5">
                    Truy cập cổng /admin theo nhóm quyền RBAC
                  </div>
                </div>
              </label>

              <label
                className={`p-3 rounded-xl border cursor-pointer transition-all flex items-start gap-2.5 ${
                  systemRole === "PARTNER_STAFF"
                    ? "border-teal-600 bg-teal-50/50 text-teal-900 shadow-2xs"
                    : "border-slate-200 hover:bg-slate-50 text-slate-700"
                }`}
              >
                <input
                  type="radio"
                  name="systemRole"
                  checked={systemRole === "PARTNER_STAFF"}
                  onChange={() => setSystemRole("PARTNER_STAFF")}
                  className="mt-0.5 w-3.5 h-3.5 text-teal-600"
                />
                <div>
                  <div className="font-bold text-xs">🏨 Nhân viên Khách sạn (STAFF)</div>
                  <div className="text-[10px] text-slate-500 mt-0.5">
                    Nhân viên lễ tân / vận hành cơ sở lưu trú
                  </div>
                </div>
              </label>
            </div>
          </div>

          {/* Họ tên & Số điện thoại */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div className="space-y-1.5">
              <label className="font-bold text-slate-700 block">
                Họ và tên nhân sự <span className="text-rose-500">*</span>
              </label>
              <input
                type="text"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="VD: Nguyễn Hoàng Minh"
                className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
              />
            </div>

            <div className="space-y-1.5">
              <label className="font-bold text-slate-700 block">
                Số điện thoại liên hệ <span className="text-rose-500">*</span>
              </label>
              <input
                type="tel"
                required
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="VD: 0905123888"
                className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
              />
            </div>
          </div>

          {/* Email & Mật khẩu */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div className="space-y-1.5">
              <label className="font-bold text-slate-700 block">
                Email đăng nhập <span className="text-rose-500">*</span>
              </label>
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="VD: minh.nguyen@mego.vn"
                className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
              />
            </div>

            <div className="space-y-1.5">
              <label className="font-bold text-slate-700 block">
                Mật khẩu khởi tạo <span className="text-rose-500">*</span>
              </label>
              <div className="relative">
                <input
                  type={showPassword ? "text" : "password"}
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Nhập mật khẩu khởi tạo"
                  className="w-full pl-3 pr-14 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  className="absolute inset-y-0 right-2 px-2 text-[11px] font-semibold text-blue-600 hover:text-blue-800 cursor-pointer"
                >
                  {showPassword ? "Ẩn" : "Hiện"}
                </button>
              </div>
            </div>
          </div>

          {/* Vai trò RBAC (chỉ áp dụng khi tạo ADMIN) */}
          {systemRole === "ADMIN" && (
            <div className="space-y-1.5">
              <label className="font-bold text-slate-700 block">
                Nhóm vai trò Phân quyền RBAC <span className="text-rose-500">*</span>
              </label>
              <select
                value={rbacRoleCode}
                onChange={(e) => setRbacRoleCode(e.target.value)}
                className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
              >
                {RBAC_ROLES.map((r) => (
                  <option key={r.code} value={r.code}>
                    {r.label}
                  </option>
                ))}
              </select>
            </div>
          )}

          {/* Phòng ban / Khu vực */}
          <div className="space-y-1.5">
            <label className="font-bold text-slate-700 block">
              Phòng ban / Đơn vị công tác
            </label>
            <input
              type="text"
              value={department}
              onChange={(e) => setDepartment(e.target.value)}
              placeholder="VD: Khối Vận hành Sàn MeGo - Chi nhánh Đà Nẵng"
              className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
            />
          </div>

          {/* Footer Actions */}
          <div className="pt-4 border-t border-slate-100 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <span className="text-[11px] text-slate-400">
              Trạng thái mặc định: <strong className="text-emerald-600">Kích hoạt ngay (Active)</strong>
            </span>
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={onClose}
                className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-xl transition-colors cursor-pointer"
              >
                Hủy bỏ
              </button>
              <button
                type="submit"
                disabled={submitting}
                className="px-4 py-2 bg-blue-600 hover:bg-blue-700 disabled:opacity-60 text-white font-bold rounded-xl shadow-sm shadow-blue-500/20 transition-colors flex items-center gap-1.5 cursor-pointer"
              >
                <span>+</span>
                <span>{submitting ? "Đang khởi tạo..." : "Tạo tài khoản nhân sự"}</span>
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
};

export default CreateStaffModal;
