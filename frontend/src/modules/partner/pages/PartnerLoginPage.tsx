import React, { useEffect } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { useTranslation } from "react-i18next";
import {
  LoginForm,
  ChristmasLoginHero,
  ChristmasFormWrapper,
  NewYearLoginHero,
  NewYearFormWrapper,
  FestivalAuthHero,
  FestivalAuthWrapper,
} from "../../guest/components/login";
import { useAppSelector } from "../../../stores/store";
import { useTheme } from "../../../contexts/ThemeContext";

const DEFAULT_PARTNER_REDIRECT = "/partner/dashboard";

const getSafePartnerRedirect = (raw: string | null): string =>
  raw &&
  raw.startsWith("/partner") &&
  !raw.startsWith("//") &&
  !raw.startsWith("/partner/login")
    ? raw
    : DEFAULT_PARTNER_REDIRECT;

export const PartnerLoginPage: React.FC = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const { isFestival, currentEvent } = useTheme();
  const { isAuthenticated, user } = useAppSelector((state) => state.auth);
  const redirectTo = getSafePartnerRedirect(searchParams.get("redirect"));

  // Đã đăng nhập ở cổng đối tác
  useEffect(() => {
    if (!isAuthenticated) return;
    if (user?.role === "PARTNER_STAFF" || (user?.role === "PARTNER" && user.approvalStatus === "APPROVED")) {
      navigate(redirectTo, { replace: true });
    } else if (user?.role === "PARTNER") {
      navigate("/partner/register/status", { replace: true });
    }
  }, [isAuthenticated, user?.role, user?.approvalStatus, navigate, redirectTo]);

  useEffect(() => {
    document.title = `${t("auth.partnerLogin.pageTitle")} | ${isFestival ? currentEvent.name : "MeGo"}`;
    window.scrollTo(0, 0);
  }, [t, isFestival, currentEvent.name]);

  const isChristmas = isFestival && currentEvent.id === "christmas";
  const isNewYear = isFestival && (currentEvent.id === "new_year" || currentEvent.id === "tet");

  return (
    <div
      className="relative min-h-screen py-6 sm:py-10 lg:py-12 px-4 sm:px-6 lg:px-8 flex items-center justify-center overflow-hidden transition-colors duration-300"
      style={{
        backgroundColor: "var(--bg-page)",
      }}
    >
      {/* Ambient Decorative Glow */}
      <div
        className="pointer-events-none absolute -top-24 -left-24 w-96 h-96 rounded-full blur-3xl opacity-20"
        style={{ backgroundColor: isFestival ? currentEvent.accentColor : "#2563EB" }}
      />
      <div
        className="pointer-events-none absolute -bottom-24 -right-24 w-96 h-96 rounded-full blur-3xl opacity-20"
        style={{ backgroundColor: isFestival ? currentEvent.colors.primary : "#4F46E5" }}
      />

      <div
        className="relative z-10 w-full max-w-[1240px] rounded-[32px] border shadow-[0_24px_60px_-15px_rgba(15,23,42,0.12)] overflow-hidden grid grid-cols-1 lg:grid-cols-[1.12fr_1fr] items-stretch transition-colors"
        style={{
          backgroundColor: "var(--bg-surface)",
          borderColor: isFestival ? currentEvent.colors.borderColor : "var(--border-default)",
        }}
      >
        {/* ── Cột trái (~53%): Partner Hero Banner ── */}
        <div className="hidden lg:block p-3.5">
          {isChristmas ? (
            <ChristmasLoginHero
              title="Cổng Đối Tác MeGo"
              subtitle="Mùa Giáng Sinh bùng nổ doanh thu cùng mạng lưới MeGo Hospitality."
              promoTitle="🌟 Gói Đối Tác Giáng Sinh"
              promoDesc="0% hoa hồng 30 ngày đầu & Hỗ trợ đồng bộ phòng 2 chiều đa nền tảng"
            />
          ) : isNewYear ? (
            <NewYearLoginHero
              isPartner={true}
              title="Cổng Đối Tác MeGo"
              subtitle="Khởi đầu năm mới bứt phá doanh thu cùng hệ sinh thái lưu trú MeGo Hospitality."
              promoTitle="🌟 Gói Đối Tác Đón Năm Mới"
              promoDesc="0% hoa hồng 30 ngày đầu & Hỗ trợ đẩy phòng dịp cao điểm lễ hội"
            />
          ) : isFestival ? (
            <FestivalAuthHero
              isPartner={true}
              title={`Cổng Đối Tác — ${currentEvent.name}`}
              subtitle={`Đồng hành cùng MeGo tăng tốc doanh thu dịp ${currentEvent.name}. Tiếp cận hàng triệu lượt khách lưu trú.`}
              promoTitle={`Gói Tiếp Thị & Quảng Bá ${currentEvent.tag}`}
              promoDesc={`Ưu đãi hoa hồng 0% trong 30 ngày đầu & hỗ trợ đồng bộ phòng 2 chiều đa nền tảng.`}
            />
          ) : (
            <FestivalAuthHero isPartner={true} />
          )}
        </div>

        {/* ── Cột phải (~47%): Partner LoginForm ── */}
        {isChristmas ? (
          <ChristmasFormWrapper
            title={t("auth.partnerLogin.title")}
            subtitle={t("auth.partnerLogin.subtitle")}
            badgeText="Christmas Partner Special"
            linkPrompt={t("auth.partnerLogin.noAccount")}
            linkText={t("auth.partnerLogin.registerLinkText")}
            linkTo="/partner/register"
            footerText="🎅 MeGo Certified OTA 2-Way Synchronization Standard"
          >
            <LoginForm
              title={t("auth.partnerLogin.title")}
              subtitle={t("auth.partnerLogin.subtitle")}
              allowedRole={["PARTNER", "PARTNER_STAFF"]}
              redirectTo={redirectTo}
              showRegisterLink={true}
              registerLink="/partner/register"
              registerPromptText={t("auth.partnerLogin.noAccount")}
              registerLinkText={t("auth.partnerLogin.registerLinkText")}
              showForgotPassword={true}
              forgotPasswordLink="/forgot-password"
              showSocialLogin={false}
            />

            <div className="mt-5 pt-3 border-t border-slate-200/60 dark:border-slate-700/60 text-center">
              <Link
                to="/"
                className="text-xs font-semibold text-slate-500 dark:text-slate-400 hover:text-[#1677FF] dark:hover:text-[#FFD700] transition-colors"
              >
                {t("auth.partnerLogin.backToGuest")}
              </Link>
            </div>
          </ChristmasFormWrapper>
        ) : isNewYear ? (
          <NewYearFormWrapper
            title={t("auth.partnerLogin.title")}
            subtitle={t("auth.partnerLogin.subtitle")}
            badgeText="New Year Partner Special"
            linkPrompt={t("auth.partnerLogin.noAccount")}
            linkText={t("auth.partnerLogin.registerLinkText")}
            linkTo="/partner/register"
            footerText="🥂 MeGo Certified OTA 2-Way Synchronization Standard"
          >
            <LoginForm
              title={t("auth.partnerLogin.title")}
              subtitle={t("auth.partnerLogin.subtitle")}
              allowedRole={["PARTNER", "PARTNER_STAFF"]}
              redirectTo={redirectTo}
              showRegisterLink={true}
              registerLink="/partner/register"
              registerPromptText={t("auth.partnerLogin.noAccount")}
              registerLinkText={t("auth.partnerLogin.registerLinkText")}
              showForgotPassword={true}
              forgotPasswordLink="/forgot-password"
              showSocialLogin={false}
            />

            <div className="mt-5 pt-3 border-t border-slate-200/60 dark:border-slate-700/60 text-center">
              <Link
                to="/"
                className="text-xs font-semibold text-slate-500 dark:text-slate-400 hover:text-[#1677FF] dark:hover:text-[#FFD700] transition-colors"
              >
                {t("auth.partnerLogin.backToGuest")}
              </Link>
            </div>
          </NewYearFormWrapper>
        ) : isFestival ? (
          <FestivalAuthWrapper
            title={t("auth.partnerLogin.title")}
            subtitle={t("auth.partnerLogin.subtitle")}
            badgeText={`🏆 CỔNG ĐỐI TÁC • ${currentEvent.tag.toUpperCase()}`}
            linkPrompt={t("auth.partnerLogin.noAccount")}
            linkText={t("auth.partnerLogin.registerLinkText")}
            linkTo="/partner/register"
            footerText="MeGo Certified OTA 2-Way Synchronization Standard"
          >
            <LoginForm
              title={t("auth.partnerLogin.title")}
              subtitle={t("auth.partnerLogin.subtitle")}
              allowedRole={["PARTNER", "PARTNER_STAFF"]}
              redirectTo={redirectTo}
              showRegisterLink={true}
              registerLink="/partner/register"
              registerPromptText={t("auth.partnerLogin.noAccount")}
              registerLinkText={t("auth.partnerLogin.registerLinkText")}
              showForgotPassword={true}
              forgotPasswordLink="/forgot-password"
              showSocialLogin={false}
            />

            <div className="mt-5 pt-3 border-t border-slate-200/60 dark:border-slate-700/60 text-center">
              <Link
                to="/"
                className="text-xs font-semibold text-slate-500 dark:text-slate-400 hover:text-[#1677FF] dark:hover:text-[#FFD700] transition-colors"
              >
                {t("auth.partnerLogin.backToGuest")}
              </Link>
            </div>
          </FestivalAuthWrapper>
        ) : (
          <div className="p-6 sm:p-10 lg:p-12 flex flex-col justify-center">
            <LoginForm
              title={t("auth.partnerLogin.title")}
              subtitle={t("auth.partnerLogin.subtitle")}
              allowedRole={["PARTNER", "PARTNER_STAFF"]}
              redirectTo={redirectTo}
              showRegisterLink={true}
              registerLink="/partner/register"
              registerPromptText={t("auth.partnerLogin.noAccount")}
              registerLinkText={t("auth.partnerLogin.registerLinkText")}
              showForgotPassword={true}
              forgotPasswordLink="/forgot-password"
              showSocialLogin={false}
            />

            <div className="mt-6 pt-4 border-t border-slate-100 dark:border-slate-800 text-center">
              <Link
                to="/"
                className="text-xs font-semibold text-slate-500 hover:text-[#1677FF] transition-colors"
              >
                {t("auth.partnerLogin.backToGuest")}
              </Link>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};

export default PartnerLoginPage;
