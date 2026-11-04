import React from "react";
import { useParams, Link } from "react-router-dom";
import PolicyLayout from "../../../components/policies/PolicyLayout";
import {
  getPolicyBySlug,
  POLICY_NAV_LIST,
} from "../../../components/policies/policyContent";

interface PolicyPageProps {
  policyKey?: string;
}

export const PolicyPage: React.FC<PolicyPageProps> = ({ policyKey }) => {
  const params = useParams();
  const slug = policyKey || params.policyId || "booking-terms";

  const policy = getPolicyBySlug(slug);

  if (!policy) {
    return (
      <div className="min-h-[60vh] flex items-center justify-center px-4 py-16 bg-[#FAF8F5]">
        <div className="max-w-xl w-full bg-white rounded-3xl border border-[#E6E1DA] p-8 sm:p-10 text-center shadow-card">
          <div className="w-14 h-14 rounded-2xl bg-[#FCEEED] text-[#A83232] font-bold text-xl flex items-center justify-center mx-auto mb-4">
            ⚠️
          </div>
          <h1 className="text-2xl font-extrabold text-[#0F223D]">
            Không tìm thấy chính sách
          </h1>
          <p className="text-sm text-slate-600 mt-2">
            Đường dẫn chính sách quý khách yêu cầu không tồn tại hoặc đã được cập nhật.
          </p>

          <div className="mt-6 text-left border-t border-[#EFECE6] pt-5">
            <h2 className="text-xs font-bold text-slate-500 uppercase tracking-wider mb-3">
              Các chính sách chính thức của MeGo:
            </h2>
            <ul className="space-y-2">
              {POLICY_NAV_LIST.map((item) => (
                <li key={item.id}>
                  <Link
                    to={item.path}
                    className="flex items-center justify-between p-2.5 rounded-xl border border-[#E6E1DA] hover:border-[#B8935A] hover:bg-[#FAF8F5] text-xs font-semibold text-[#0F223D] transition-colors"
                  >
                    <span>{item.label}</span>
                    <span className="text-[#B8935A]">&rarr;</span>
                  </Link>
                </li>
              ))}
            </ul>
          </div>

          <div className="mt-6">
            <Link
              to="/"
              className="inline-block px-5 py-2.5 rounded-xl bg-[#0F223D] text-[#FAF8F5] text-xs font-bold hover:bg-[#1E3A5F] transition-colors"
            >
              &larr; Quay lại trang chủ
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return <PolicyLayout policy={policy} />;
};

export default PolicyPage;
