import React, { useState, useEffect } from "react";
import { useSearchParams, useNavigate, useLocation } from "react-router-dom";
import { toast } from "react-toastify";
import { RegisterHero, RegisterForm, type RegisterFormValues } from "../components/register";
import {
  ChristmasLoginHero,
  ChristmasFormWrapper,
  NewYearLoginHero,
  NewYearFormWrapper,
  FestivalAuthWrapper,
  FestivalAuthHero,
} from "../components/login";
import { useAppSelector } from "../../../stores/store";
import { AuthService, getPostLoginPath } from "../../../services/auth.service";
import { useTheme } from "../../../contexts/ThemeContext";

export const RegisterPage: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const { isFestival, currentEvent } = useTheme();

  const { isAuthenticated, user } = useAppSelector((state) => state.auth);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  // Redirect nội bộ (nếu có)
  const explicitRedirect =
    searchParams.get("redirect") ||
    (location.state as { from?: string } | undefined)?.from ||
    null;

  // Redirect if already authenticated
  useEffect(() => {
    if (isAuthenticated) {
      navigate(getPostLoginPath(user?.role, explicitRedirect), {
        replace: true,
      });
    }
  }, [isAuthenticated, user?.role, navigate, explicitRedirect]);

  useEffect(() => {
    document.title = `Đăng ký thành viên MeGo Club | ${isFestival ? currentEvent.name : "Nhận ngay 500 điểm thưởng"}`;
    window.scrollTo(0, 0);
  }, [isFestival, currentEvent.name]);

  // Form submit handler — POST /api/auth/register → chuyển sang nhập OTP
  const handleRegisterSubmit = async (values: RegisterFormValues) => {
    setIsLoading(true);
    setErrorMessage(null);

    try {
      const res = await AuthService.register({
        email: values.email,
        password: values.password,
        fullName: values.fullName,
        phone: values.phoneNumber || undefined,
      });

      toast.success(res.message || "Đăng ký thành công! Vui lòng kiểm tra email.", {
        position: "top-right",
        autoClose: 5000,
      });

      const params = new URLSearchParams({ email: values.email });
      if (explicitRedirect) params.set("redirect", explicitRedirect);
      navigate(`/verify-email?${params.toString()}`, { replace: true });
    } catch (err) {
      setErrorMessage(
        err instanceof Error ? err.message : "Đăng ký thất bại. Vui lòng thử lại."
      );
    } finally {
      setIsLoading(false);
    }
  };

  // Social OAuth click handler
  const handleSocialClick = (provider: "google" | "facebook" | "apple") => {
    const providerNames = {
      google: "Google OAuth 2.0",
      facebook: "Facebook Login",
      apple: "Apple ID",
    };
    toast.info(
      `Cổng đăng ký nhanh qua ${providerNames[provider]} chưa được hỗ trợ. Vui lòng hoàn tất biểu mẫu đăng ký tiêu chuẩn.`,
      { autoClose: 4000 }
    );
  };

  const loginUrl = `/login${
    searchParams.toString() ? `?${searchParams.toString()}` : ""
  }`;
  const isChristmas = isFestival && currentEvent.id === "christmas";
  const isNewYear = isFestival && (currentEvent.id === "new_year" || currentEvent.id === "tet");

  return (
    <div
      className="relative min-h-[calc(100vh-140px)] py-6 sm:py-10 lg:py-12 px-4 sm:px-6 lg:px-8 flex items-center justify-center overflow-hidden transition-colors duration-300"
      style={{
        backgroundColor: "var(--bg-page)",
      }}
    >
      {/* Ambient Decorative Glow */}
      <div
        className="pointer-events-none absolute -top-24 -left-24 w-96 h-96 rounded-full blur-3xl opacity-20"
        style={{ backgroundColor: isFestival ? currentEvent.accentColor : "#3B82F6" }}
      />
      <div
        className="pointer-events-none absolute -bottom-24 -right-24 w-96 h-96 rounded-full blur-3xl opacity-20"
        style={{ backgroundColor: isFestival ? currentEvent.colors.primary : "#6366F1" }}
      />

      <div
        className="relative z-10 w-full max-w-[1240px] rounded-[32px] border shadow-[0_24px_60px_-15px_rgba(15,23,42,0.12)] overflow-hidden grid grid-cols-1 lg:grid-cols-[1.12fr_1fr] items-stretch transition-colors"
        style={{
          backgroundColor: "var(--bg-surface)",
          borderColor: isFestival ? currentEvent.colors.borderColor : "var(--border-default)",
        }}
      >
        {/* ── Cột trái (~53%): Brand Hero Banner ── */}
        <div className="hidden lg:block p-3.5">
          {isChristmas ? (
            <ChristmasLoginHero
              title="Gia nhập MeGo Club"
              subtitle={
                <>
                  Mở khóa kỳ nghỉ đặc quyền cùng{" "}
                  <span className="font-bold" style={{ color: "#8F101C" }}>
                    MEGO
                  </span>
                  .
                </>
              }
              promoTitle="🌟 Quà tặng thành viên mới"
              promoDesc="Đăng ký ngay & nhận 500 MeGo Points cùng ưu đãi mùa lễ hội"
            />
          ) : isNewYear ? (
            <NewYearLoginHero
              title="Gia nhập MeGo Club"
              subtitle={
                <>
                  Khởi đầu năm mới với kỳ nghỉ đặc quyền cùng{" "}
                  <span className="font-extrabold text-[#FFD700]">MEGO</span>.
                </>
              }
              promoTitle="🌟 Quà tặng Thành viên Mới"
              promoDesc="Đăng ký ngay & nhận 500 MeGo Points cùng voucher đón xuân rạng rỡ"
            />
          ) : isFestival ? (
            <FestivalAuthHero
              title="Gia nhập MeGo Club"
              subtitle={`Mở khóa ưu đãi kỳ nghỉ mùa ${currentEvent.name} đặc quyền cùng MEGO.`}
              promoTitle={`🌟 Quà tặng Thành viên Mới: ${currentEvent.tag}`}
              promoDesc={`Đăng ký ngay & nhận ngay 500 MeGo Points cùng voucher ${currentEvent.discountText}.`}
            />
          ) : (
            <RegisterHero />
          )}
        </div>

        {/* ── Cột phải (~47%): Register Form ── */}
        {isChristmas ? (
          <ChristmasFormWrapper
            title="Đăng ký tài khoản"
            badgeText="Đặc Quyền Hội Viên"
            subtitle={
              <>
                Gia nhập <span className="font-bold text-[#FFD700]">MEGO Club</span> để nhận ngay 500 điểm thưởng.
              </>
            }
            linkPrompt="Đã có tài khoản MeGo?"
            linkText="Đăng nhập ngay"
            linkTo={loginUrl}
          >
            <RegisterForm
              isLoading={isLoading}
              errorMessage={errorMessage}
              onSubmit={handleRegisterSubmit}
              onSocialClick={handleSocialClick}
              loginLink={loginUrl}
              showLoginLink={false}
              showHeader={false}
            />
          </ChristmasFormWrapper>
        ) : isNewYear ? (
          <NewYearFormWrapper
            title="Đăng ký tài khoản"
            badgeText="Đặc Quyền Năm Mới"
            subtitle={
              <>
                Gia nhập <span className="font-bold text-[#FFD700]">MEGO Club</span> để nhận ngay 500 điểm thưởng.
              </>
            }
            linkPrompt="Đã có tài khoản MeGo?"
            linkText="Đăng nhập ngay"
            linkTo={loginUrl}
          >
            <RegisterForm
              isLoading={isLoading}
              errorMessage={errorMessage}
              onSubmit={handleRegisterSubmit}
              onSocialClick={handleSocialClick}
              loginLink={loginUrl}
              showLoginLink={false}
              showHeader={false}
            />
          </NewYearFormWrapper>
        ) : isFestival ? (
          <FestivalAuthWrapper
            title="Đăng ký tài khoản"
            subtitle={
              <>
                Gia nhập <span className="font-bold text-[#FFD700]">MEGO Club</span> để nhận ngay 500 điểm thưởng.
              </>
            }
            linkPrompt="Đã có tài khoản MeGo?"
            linkText="Đăng nhập ngay"
            linkTo={loginUrl}
          >
            <RegisterForm
              isLoading={isLoading}
              errorMessage={errorMessage}
              onSubmit={handleRegisterSubmit}
              onSocialClick={handleSocialClick}
              loginLink={loginUrl}
              showLoginLink={false}
              showHeader={false}
            />
          </FestivalAuthWrapper>
        ) : (
          <div className="p-6 sm:p-9 lg:p-11 flex flex-col justify-center">
            <RegisterForm
              isLoading={isLoading}
              errorMessage={errorMessage}
              onSubmit={handleRegisterSubmit}
              onSocialClick={handleSocialClick}
              loginLink={loginUrl}
            />
          </div>
        )}
      </div>
    </div>
  );
};

export default RegisterPage;
